package com.example.data.php

import com.example.data.telegram.TelegramUpdate

data class PhpSyntaxIssue(
  val line: Int,
  val message: String,
  val isSecurityBlock: Boolean = false,
)

data class PhpValidationResult(
  val isValid: Boolean,
  val issues: List<PhpSyntaxIssue>,
) {
  val summary: String
    get() = if (isValid) {
      "Syntax OK — No syntax or security issues detected."
    } else {
      issues.joinToString("\n") { "Line ${it.line}: ${it.message}" }
    }
}

sealed interface BotAction {
  data class SendMessage(val chatId: Long, val text: String, val inlineKeyboardJson: String? = null) : BotAction
  data class SendPhoto(val chatId: Long, val photoUrl: String, val caption: String?) : BotAction
  data class SendDocument(val chatId: Long, val docUrl: String, val caption: String?) : BotAction
  data class EditMessageText(val chatId: Long, val messageId: Long, val text: String) : BotAction
  data class AnswerCallbackQuery(val callbackQueryId: String, val text: String) : BotAction
}

data class PhpExecutionResult(
  val actions: List<BotAction>,
  val logs: List<String>,
  val matchedBranch: Boolean,
)

/**
 * Provides:
 * 1) Strict PHP syntax & security validator blocking dangerous shell/system functions.
 * 2) Safe in-process PHP-subset interpreter for Direct Polling mode so user scripts like
 *    `if ($text == "/start") { sendMessage($chat_id, "স্বাগতম!"); }` actually execute against
 *    real Telegram updates without unrestricted PHP server execution.
 */
object PhpBotEngine {

  val DEFAULT_BOT_CODE = """
<?php
// Easy Bot Manager — Bot Entrypoint
// Available variables: ${'$'}text, ${'$'}chat_id, ${'$'}user_id, ${'$'}first_name, ${'$'}username, ${'$'}message_id, ${'$'}callback_data
// SDK functions: sendMessage(), sendPhoto(), sendDocument(), editMessageText(), answerCallbackQuery()

if (${'$'}text == "/start") {
    sendMessage(
        ${'$'}chat_id,
        "স্বাগতম! Easy Bot Manager-এ আপনাকে স্বাগতম।"
    );
} elseif (${'$'}text == "/help") {
    sendMessage(
        ${'$'}chat_id,
        "Available commands:\n/start - Welcome message\n/help - Show help\n/id - Your Telegram chat ID"
    );
} elseif (${'$'}text == "/id") {
    sendMessage(${'$'}chat_id, "Your Chat ID: " . ${'$'}chat_id);
}
?>
""".trimIndent()

  private val blockedFunctions = listOf(
    "exec", "shell_exec", "system", "passthru", "popen", "proc_open",
    "pcntl_exec", "eval", "assert", "unlink", "rmdir", "file_put_contents",
    "file_get_contents", "fopen", "curl_init", "phpinfo",
  )

  fun validate(code: String): PhpValidationResult {
    val issues = mutableListOf<PhpSyntaxIssue>()
    val trimmed = code.trim()
    if (trimmed.isEmpty()) {
      return PhpValidationResult(false, listOf(PhpSyntaxIssue(1, "PHP file is empty.")))
    }
    if (!trimmed.startsWith("<?php")) {
      issues.add(PhpSyntaxIssue(1, "Missing opening tag '<?php'."))
    }

    var paren = 0
    var brace = 0
    var bracket = 0
    var inSingle = false
    var inDouble = false
    var inLineComment = false
    var inBlockComment = false
    var line = 1
    var i = 0
    while (i < code.length) {
      val c = code[i]
      val next = code.getOrNull(i + 1)
      if (c == '\n') {
        line++
        inLineComment = false
        i++
        continue
      }
      if (inLineComment) {
        i++
        continue
      }
      if (inBlockComment) {
        if (c == '*' && next == '/') {
          inBlockComment = false
          i += 2
        } else {
          i++
        }
        continue
      }
      if (inSingle) {
        if (c == '\\') i += 2 else {
          if (c == '\'') inSingle = false
          i++
        }
        continue
      }
      if (inDouble) {
        if (c == '\\') i += 2 else {
          if (c == '"') inDouble = false
          i++
        }
        continue
      }
      if (c == '/' && next == '/') {
        inLineComment = true
        i += 2
        continue
      }
      if (c == '#') {
        inLineComment = true
        i++
        continue
      }
      if (c == '/' && next == '*') {
        inBlockComment = true
        i += 2
        continue
      }
      when (c) {
        '\'' -> inSingle = true
        '"' -> inDouble = true
        '(' -> paren++
        ')' -> {
          paren--
          if (paren < 0) {
            issues.add(PhpSyntaxIssue(line, "Unexpected closing parenthesis ')'."))
            paren = 0
          }
        }
        '{' -> brace++
        '}' -> {
          brace--
          if (brace < 0) {
            issues.add(PhpSyntaxIssue(line, "Unexpected closing brace '}'."))
            brace = 0
          }
        }
        '[' -> bracket++
        ']' -> {
          bracket--
          if (bracket < 0) {
            issues.add(PhpSyntaxIssue(line, "Unexpected closing bracket ']'."))
            bracket = 0
          }
        }
      }
      i++
    }

    if (inSingle || inDouble) issues.add(PhpSyntaxIssue(line, "Unclosed string literal."))
    if (inBlockComment) issues.add(PhpSyntaxIssue(line, "Unclosed block comment '/*'."))
    if (paren != 0) issues.add(PhpSyntaxIssue(line, "Unbalanced parentheses '(' / ')'."))
    if (brace != 0) issues.add(PhpSyntaxIssue(line, "Unbalanced braces '{' / '}'."))
    if (bracket != 0) issues.add(PhpSyntaxIssue(line, "Unbalanced brackets '[' / ']'."))

    // Security scan + basic semicolon check on lines calling SDK functions
    val lines = code.lines()
    lines.forEachIndexed { idx, rawLine ->
      val lineNo = idx + 1
      val stripped = rawLine.trim()
      if (stripped.startsWith("//") || stripped.startsWith("#") || stripped.startsWith("/*") || stripped.startsWith("*")) {
        return@forEachIndexed
      }
      for (fn in blockedFunctions) {
        val pattern = Regex("\\b$fn\\s*\\(")
        if (pattern.containsMatchIn(stripped)) {
          issues.add(
            PhpSyntaxIssue(
              line = lineNo,
              message = "Blocked function '$fn()' is restricted for sandbox isolation.",
              isSecurityBlock = true,
            )
          )
        }
      }
    }

    // Check missing semicolon after single-line sendMessage/sendPhoto/answerCallbackQuery calls
    val sdkMissingSemi = Regex("""(sendMessage|sendPhoto|sendDocument|editMessageText|answerCallbackQuery)\s*\([^;{}]*\)\s*(?=(?:\}|elseif|else|\?>))""")
    sdkMissingSemi.findAll(code).forEach { match ->
      val ln = code.substring(0, match.range.first).count { it == '\n' } + 1
      issues.add(PhpSyntaxIssue(ln, "Expected ';' after ${match.groupValues[1]}() call."))
    }

    return PhpValidationResult(issues.isEmpty(), issues)
  }

  /**
   * Executes safe PHP bot logic (if / elseif / else blocks + SDK calls) against a real Telegram update.
   */
  fun execute(code: String, update: TelegramUpdate): PhpExecutionResult {
    val validation = validate(code)
    if (!validation.isValid) {
      return PhpExecutionResult(
        actions = emptyList(),
        logs = listOf("PHP validation error: ${validation.summary}"),
        matchedBranch = false,
      )
    }

    val env = mutableMapOf(
      "text" to (update.text ?: ""),
      "chat_id" to update.chatId.toString(),
      "user_id" to update.userId.toString(),
      "first_name" to update.firstName,
      "last_name" to (update.lastName ?: ""),
      "username" to (update.username ?: ""),
      "message_id" to (update.messageId?.toString() ?: "0"),
      "callback_data" to (update.callbackData ?: ""),
      "callback_query_id" to (update.callbackQueryId ?: ""),
    )

    val cleaned = stripTagsAndComments(code)
    val actions = mutableListOf<BotAction>()
    val logs = mutableListOf<String>()
    var matchedAny = false

    var pos = 0
    while (pos < cleaned.length) {
      val ifMatch = Regex("""\bif\s*\(""").find(cleaned, pos)
      if (ifMatch == null) {
        // Check standalone SDK calls outside if blocks
        val remaining = cleaned.substring(pos)
        if (remaining.contains("sendMessage") || remaining.contains("answerCallbackQuery")) {
          executeBlock(remaining, env, update, actions, logs)
        }
        break
      }

      // Parse full if / elseif / else chain
      var chainMatched = false
      var cursor = ifMatch.range.first
      while (cursor < cleaned.length) {
        val sub = cleaned.substring(cursor).trimStart()
        val leadWs = cleaned.substring(cursor).length - sub.length
        cursor += leadWs

        when {
          sub.startsWith("if") && Regex("""^if\s*\(""").containsMatchIn(sub) -> {
            val openParen = cleaned.indexOf('(', cursor)
            val closeParen = findMatching(cleaned, openParen, '(', ')')
            if (closeParen == -1) return PhpExecutionResult(actions, logs + "Unclosed if(", matchedAny)
            val cond = cleaned.substring(openParen + 1, closeParen)
            val openBrace = cleaned.indexOf('{', closeParen)
            val closeBrace = findMatching(cleaned, openBrace, '{', '}')
            if (openBrace == -1 || closeBrace == -1) return PhpExecutionResult(actions, logs + "Unclosed if{", matchedAny)
            val body = cleaned.substring(openBrace + 1, closeBrace)
            if (evaluateCondition(cond, env)) {
              chainMatched = true
              matchedAny = true
              executeBlock(body, env, update, actions, logs)
            }
            cursor = closeBrace + 1
          }
          sub.startsWith("elseif") && Regex("""^elseif\s*\(""").containsMatchIn(sub) -> {
            val openParen = cleaned.indexOf('(', cursor)
            val closeParen = findMatching(cleaned, openParen, '(', ')')
            val openBrace = cleaned.indexOf('{', closeParen)
            val closeBrace = findMatching(cleaned, openBrace, '{', '}')
            if (closeParen == -1 || openBrace == -1 || closeBrace == -1) break
            val cond = cleaned.substring(openParen + 1, closeParen)
            val body = cleaned.substring(openBrace + 1, closeBrace)
            if (!chainMatched && evaluateCondition(cond, env)) {
              chainMatched = true
              matchedAny = true
              executeBlock(body, env, update, actions, logs)
            }
            cursor = closeBrace + 1
          }
          sub.startsWith("else") && Regex("""^else\s*\{""").containsMatchIn(sub) -> {
            val openBrace = cleaned.indexOf('{', cursor)
            val closeBrace = findMatching(cleaned, openBrace, '{', '}')
            if (openBrace == -1 || closeBrace == -1) break
            val body = cleaned.substring(openBrace + 1, closeBrace)
            if (!chainMatched) {
              matchedAny = true
              executeBlock(body, env, update, actions, logs)
            }
            cursor = closeBrace + 1
            break
          }
          else -> break
        }
      }
      pos = cursor
    }

    return PhpExecutionResult(actions, logs, matchedAny)
  }

  private fun stripTagsAndComments(raw: String): String {
    val sb = StringBuilder()
    var i = 0
    var inSingle = false
    var inDouble = false
    var inLine = false
    var inBlock = false
    val body = raw.replace("<?php", "").replace("?>", "")
    while (i < body.length) {
      val c = body[i]
      val next = body.getOrNull(i + 1)
      if (inLine) {
        if (c == '\n') {
          inLine = false
          sb.append('\n')
        }
        i++
        continue
      }
      if (inBlock) {
        if (c == '*' && next == '/') {
          inBlock = false
          i += 2
        } else i++
        continue
      }
      if (inSingle) {
        sb.append(c)
        if (c == '\\' && next != null) {
          sb.append(next)
          i += 2
        } else {
          if (c == '\'') inSingle = false
          i++
        }
        continue
      }
      if (inDouble) {
        sb.append(c)
        if (c == '\\' && next != null) {
          sb.append(next)
          i += 2
        } else {
          if (c == '"') inDouble = false
          i++
        }
        continue
      }
      if (c == '/' && next == '/') {
        inLine = true
        i += 2
        continue
      }
      if (c == '#') {
        inLine = true
        i++
        continue
      }
      if (c == '/' && next == '*') {
        inBlock = true
        i += 2
        continue
      }
      if (c == '\'') inSingle = true
      if (c == '"') inDouble = true
      sb.append(c)
      i++
    }
    return sb.toString()
  }

  private fun findMatching(text: String, openIndex: Int, openChar: Char, closeChar: Char): Int {
    if (openIndex < 0 || openIndex >= text.length) return -1
    var depth = 0
    var inSingle = false
    var inDouble = false
    var i = openIndex
    while (i < text.length) {
      val c = text[i]
      if (inSingle) {
        if (c == '\\') i += 2 else { if (c == '\'') inSingle = false; i++ }
        continue
      }
      if (inDouble) {
        if (c == '\\') i += 2 else { if (c == '"') inDouble = false; i++ }
        continue
      }
      if (c == '\'') inSingle = true
      else if (c == '"') inDouble = true
      else if (c == openChar) depth++
      else if (c == closeChar) {
        depth--
        if (depth == 0) return i
      }
      i++
    }
    return -1
  }

  private fun evaluateCondition(rawCond: String, env: Map<String, String>): Boolean {
    val cond = rawCond.trim()
    if (cond.contains("||")) {
      return cond.split("||").any { evaluateCondition(it, env) }
    }
    if (cond.contains("&&")) {
      return cond.split("&&").all { evaluateCondition(it, env) }
    }
    // str_contains($text, "hello")
    Regex("""^str_contains\s*\((.+),(.+)\)$""").matchEntire(cond)?.let { m ->
      val hay = evalExpr(m.groupValues[1], env)
      val needle = evalExpr(m.groupValues[2], env)
      return hay.contains(needle, ignoreCase = false)
    }
    // Equality / inequality
    for (op in listOf("===", "!==", "==", "!=")) {
      val idx = indexOfOperatorOutsideQuotes(cond, op)
      if (idx != -1) {
        val left = evalExpr(cond.substring(0, idx), env)
        val right = evalExpr(cond.substring(idx + op.length), env)
        return when (op) {
          "==", "===" -> left == right
          "!=", "!==" -> left != right
          else -> false
        }
      }
    }
    return evalExpr(cond, env).let { it.isNotEmpty() && it != "0" && !it.equals("false", ignoreCase = true) }
  }

  private fun executeBlock(
    block: String,
    env: Map<String, String>,
    update: TelegramUpdate,
    actions: MutableList<BotAction>,
    logs: MutableList<String>,
  ) {
    val callRegex = Regex("""(sendMessage|sendPhoto|sendDocument|editMessageText|answerCallbackQuery)\s*\(""")
    var searchStart = 0
    while (searchStart < block.length) {
      val m = callRegex.find(block, searchStart) ?: break
      val fnName = m.groupValues[1]
      val openParen = m.range.last
      val closeParen = findMatching(block, openParen, '(', ')')
      if (closeParen == -1) break
      val argsStr = block.substring(openParen + 1, closeParen)
      val args = splitArgs(argsStr).map { evalExpr(it, env) }
      when (fnName) {
        "sendMessage" -> if (args.size >= 2) {
          val chatId = args[0].toLongOrNull() ?: update.chatId
          val msgText = args[1]
          val markup = args.getOrNull(2)?.takeIf { it.startsWith("[") }
          actions.add(BotAction.SendMessage(chatId, msgText, markup))
          logs.add("sendMessage($chatId, \"${msgText.take(60)}\")")
        }
        "sendPhoto" -> if (args.size >= 2) {
          val chatId = args[0].toLongOrNull() ?: update.chatId
          actions.add(BotAction.SendPhoto(chatId, args[1], args.getOrNull(2)))
          logs.add("sendPhoto($chatId)")
        }
        "sendDocument" -> if (args.size >= 2) {
          val chatId = args[0].toLongOrNull() ?: update.chatId
          actions.add(BotAction.SendDocument(chatId, args[1], args.getOrNull(2)))
          logs.add("sendDocument($chatId)")
        }
        "editMessageText" -> if (args.size >= 3) {
          val chatId = args[0].toLongOrNull() ?: update.chatId
          val msgId = args[1].toLongOrNull() ?: (update.messageId ?: 0L)
          actions.add(BotAction.EditMessageText(chatId, msgId, args[2]))
          logs.add("editMessageText($chatId, $msgId)")
        }
        "answerCallbackQuery" -> if (args.isNotEmpty()) {
          val cbId = args[0].ifBlank { update.callbackQueryId ?: "" }
          if (cbId.isNotBlank()) {
            actions.add(BotAction.AnswerCallbackQuery(cbId, args.getOrElse(1) { "" }))
            logs.add("answerCallbackQuery()")
          }
        }
      }
      searchStart = closeParen + 1
    }
  }

  private fun evalExpr(raw: String, env: Map<String, String>): String {
    val parts = splitConcat(raw.trim())
    return parts.joinToString("") { evalAtom(it.trim(), env) }
  }

  private fun evalAtom(atom: String, env: Map<String, String>): String {
    if (atom.isEmpty()) return ""
    // strtolower(...)
    Regex("""^strtolower\s*\((.+)\)$""").matchEntire(atom)?.let {
      return evalExpr(it.groupValues[1], env).lowercase()
    }
    // trim(...)
    Regex("""^trim\s*\((.+)\)$""").matchEntire(atom)?.let {
      return evalExpr(it.groupValues[1], env).trim()
    }
    if (atom.startsWith("$")) {
      return env[atom.drop(1)] ?: ""
    }
    if (atom.startsWith("\"") && atom.endsWith("\"") && atom.length >= 2) {
      val inner = atom.substring(1, atom.length - 1)
      return unescape(inner).replace(Regex("""\$([a-zA-Z_][a-zA-Z0-9_]*)""")) { m ->
        env[m.groupValues[1]] ?: ""
      }
    }
    if (atom.startsWith("'") && atom.endsWith("'") && atom.length >= 2) {
      return atom.substring(1, atom.length - 1).replace("\\'", "'").replace("\\\\", "\\")
    }
    return atom
  }

  private fun unescape(s: String): String =
    s.replace("\\n", "\n")
      .replace("\\r", "\r")
      .replace("\\t", "\t")
      .replace("\\\"", "\"")
      .replace("\\\\", "\\")

  private fun splitArgs(argsStr: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var inSingle = false
    var inDouble = false
    var depth = 0
    var i = 0
    while (i < argsStr.length) {
      val c = argsStr[i]
      if (inSingle) {
        cur.append(c)
        if (c == '\\' && i + 1 < argsStr.length) { cur.append(argsStr[i + 1]); i += 2; continue }
        if (c == '\'') inSingle = false
      } else if (inDouble) {
        cur.append(c)
        if (c == '\\' && i + 1 < argsStr.length) { cur.append(argsStr[i + 1]); i += 2; continue }
        if (c == '"') inDouble = false
      } else {
        when (c) {
          '\'' -> { inSingle = true; cur.append(c) }
          '"' -> { inDouble = true; cur.append(c) }
          '(', '[' -> { depth++; cur.append(c) }
          ')', ']' -> { depth--; cur.append(c) }
          ',' -> if (depth == 0) { out.add(cur.toString().trim()); cur.clear() } else cur.append(c)
          else -> cur.append(c)
        }
      }
      i++
    }
    if (cur.isNotBlank()) out.add(cur.toString().trim())
    return out
  }

  private fun splitConcat(expr: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var inSingle = false
    var inDouble = false
    var depth = 0
    var i = 0
    while (i < expr.length) {
      val c = expr[i]
      if (inSingle) {
        cur.append(c)
        if (c == '\\' && i + 1 < expr.length) { cur.append(expr[i + 1]); i += 2; continue }
        if (c == '\'') inSingle = false
      } else if (inDouble) {
        cur.append(c)
        if (c == '\\' && i + 1 < expr.length) { cur.append(expr[i + 1]); i += 2; continue }
        if (c == '"') inDouble = false
      } else {
        when (c) {
          '\'' -> { inSingle = true; cur.append(c) }
          '"' -> { inDouble = true; cur.append(c) }
          '(' -> { depth++; cur.append(c) }
          ')' -> { depth--; cur.append(c) }
          '.' -> if (depth == 0) { out.add(cur.toString()); cur.clear() } else cur.append(c)
          else -> cur.append(c)
        }
      }
      i++
    }
    if (cur.isNotBlank()) out.add(cur.toString())
    return out
  }

  private fun indexOfOperatorOutsideQuotes(s: String, op: String): Int {
    var inSingle = false
    var inDouble = false
    var i = 0
    while (i <= s.length - op.length) {
      val c = s[i]
      if (inSingle) {
        if (c == '\\') i += 2 else { if (c == '\'') inSingle = false; i++ }
        continue
      }
      if (inDouble) {
        if (c == '\\') i += 2 else { if (c == '"') inDouble = false; i++ }
        continue
      }
      if (c == '\'') inSingle = true
      else if (c == '"') inDouble = true
      else if (s.startsWith(op, i)) return i
      i++
    }
    return -1
  }
}
