package com.example.data.repository

import com.example.core.security.TokenCryptoManager
import com.example.data.model.BotAutomation
import com.example.data.model.BotCommand
import com.example.data.model.BotKeyboard
import com.example.data.model.BotRecord
import com.example.data.php.BotAction
import com.example.data.php.PhpBotEngine
import com.example.data.telegram.TelegramApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages real Telegram bot lifecycle operations:
 * - Start: validates token via getMe, either configures HTTPS webhook (external PHP 8.2+ mode)
 *   or starts real active getUpdates long-polling executing the user's saved PHP code, commands,
 *   inline keyboards, and auto-replies against real Telegram updates.
 * - Stop: cancels active polling job or removes webhook, writes accurate status to Firestore.
 * - Restart: stops cleanly, reconnects Telegram integration, logs event.
 */
class BotRuntimeManager(private val repository: BotRepository) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val activeJobs = ConcurrentHashMap<String, Job>()

  fun isLocallyPolling(botId: String): Boolean = activeJobs[botId]?.isActive == true

  suspend fun startBot(bot: BotRecord): Result<String> {
    val token = TokenCryptoManager.decrypt(bot.encryptedToken, bot.tokenIv)
      ?: return Result.failure(IllegalStateException("Bot token cannot be decrypted on this device. Rotate or re-enter the token in Bot Settings."))

    val me = TelegramApiClient.getMe(token)
    if (!me.ok || me.data == null) {
      val err = me.errorDescription ?: "Failed to verify bot token with Telegram API."
      repository.updateBotFields(bot.id, mapOf("status" to "error", "lastError" to err))
      repository.appendBotLog(bot.id, bot.ownerId, "error", "runtime", "Start failed: $err")
      return Result.failure(IllegalStateException(err))
    }

    if (bot.executionMode == "webhook") {
      val url = bot.webhookUrl.orEmpty()
      if (!TokenCryptoManager.isValidHttpsWebhookUrl(url)) {
        val msg = "External PHP Webhook mode requires a valid public HTTPS URL in Bot Settings."
        repository.updateBotFields(bot.id, mapOf("status" to "error", "lastError" to msg))
        repository.appendBotLog(bot.id, bot.ownerId, "error", "webhook", msg)
        return Result.failure(IllegalStateException(msg))
      }
      val hookRes = TelegramApiClient.setWebhook(token, url)
      if (!hookRes.ok) {
        val err = hookRes.errorDescription ?: "Telegram setWebhook failed."
        repository.updateBotFields(bot.id, mapOf("status" to "error", "lastError" to err))
        repository.appendBotLog(bot.id, bot.ownerId, "error", "webhook", err)
        return Result.failure(IllegalStateException(err))
      }
      repository.updateBotFields(bot.id, mapOf("status" to "running", "lastError" to ""))
      repository.appendBotLog(bot.id, bot.ownerId, "ok", "webhook", "Connected HTTPS webhook for @${me.data.username}.")
      return Result.success("Webhook active for @${me.data.username}")
    }

    // Direct Active Polling mode
    stopPollingJob(bot.id)
    TelegramApiClient.deleteWebhook(token)

    repository.updateBotFields(bot.id, mapOf("status" to "running", "lastError" to ""))
    repository.appendBotLog(bot.id, bot.ownerId, "ok", "polling", "Started active Telegram polling for @${me.data.username}.")

    val job = scope.launch {
      var offset = 0L
      while (isActive) {
        try {
          val updatesRes = TelegramApiClient.getUpdates(token, offset, timeoutSeconds = 8)
          if (!updatesRes.ok) {
            val err = updatesRes.errorDescription ?: "Polling error"
            repository.appendBotLog(bot.id, bot.ownerId, "warn", "polling", err)
            delay(4000)
            continue
          }
          val updates = updatesRes.data.orEmpty()
          if (updates.isNotEmpty()) {
            val phpCode = repository.observeBotCode(bot.id, bot.ownerId).first()?.content.orEmpty()
            val commands: List<BotCommand> = repository.observeCommands(bot.id, bot.ownerId).first()
            val keyboards: List<BotKeyboard> = repository.observeKeyboards(bot.id, bot.ownerId).first()
            val automations: List<BotAutomation> = repository.observeAutomations(bot.id, bot.ownerId).first()

            for (upd in updates) {
              offset = maxOf(offset, upd.updateId + 1)

              // Register Telegram user if enabled
              if (bot.userRegistrationEnabled) {
                val refCode = upd.text?.takeIf { it.startsWith("/start ") }?.removePrefix("/start ")?.trim()
                repository.upsertTelegramBotUser(
                  botId = bot.id,
                  ownerUid = bot.ownerId,
                  tgUserId = upd.userId,
                  firstName = upd.firstName,
                  lastName = upd.lastName,
                  username = upd.username,
                  referredBy = refCode,
                )
              }

              // 1) Execute user's saved PHP bot code first
              var handled = false
              if (phpCode.isNotBlank()) {
                val phpRes = PhpBotEngine.execute(phpCode, upd)
                phpRes.logs.forEach { line ->
                  repository.appendBotLog(bot.id, bot.ownerId, "info", "php", line)
                }
                for (action in phpRes.actions) {
                  handled = true
                  when (action) {
                    is BotAction.SendMessage ->
                      TelegramApiClient.sendMessage(token, action.chatId, action.text, action.inlineKeyboardJson)
                    is BotAction.SendPhoto ->
                      TelegramApiClient.sendPhoto(token, action.chatId, action.photoUrl, action.caption)
                    is BotAction.SendDocument ->
                      TelegramApiClient.sendDocument(token, action.chatId, action.docUrl, action.caption)
                    is BotAction.EditMessageText ->
                      TelegramApiClient.editMessageText(token, action.chatId, action.messageId, action.text)
                    is BotAction.AnswerCallbackQuery ->
                      TelegramApiClient.answerCallbackQuery(token, action.callbackQueryId, action.text)
                  }
                }
              }

              // 2) Fallback: check Inline Keyboard triggers
              val msgText = upd.text?.trim().orEmpty()
              if (!handled && msgText.isNotEmpty()) {
                val kb = keyboards.firstOrNull { it.triggerCommand.equals(msgText, ignoreCase = true) }
                if (kb != null) {
                  TelegramApiClient.sendMessage(token, upd.chatId, kb.messageText.ifBlank { kb.name }, kb.rowsJson)
                  repository.appendBotLog(bot.id, bot.ownerId, "ok", "keyboard", "Sent inline keyboard '${kb.name}' to ${upd.chatId}")
                  handled = true
                }
              }

              // 3) Fallback: custom Commands
              if (!handled && msgText.startsWith("/")) {
                val cmdToken = msgText.substringBefore(' ').lowercase()
                val cmd = commands.firstOrNull { it.enabled && it.command.equals(cmdToken, ignoreCase = true) }
                if (cmd != null && cmd.responseText.isNotBlank()) {
                  TelegramApiClient.sendMessage(token, upd.chatId, cmd.responseText)
                  repository.appendBotLog(bot.id, bot.ownerId, "ok", "command", "Executed $cmdToken for ${upd.chatId}")
                  handled = true
                }
              }

              // 4) Fallback: Auto-reply rules
              if (!handled && msgText.isNotEmpty()) {
                val rule = automations.firstOrNull {
                  it.enabled && it.kind == "auto_reply" &&
                    !it.triggerText.isNullOrBlank() &&
                    msgText.contains(it.triggerText, ignoreCase = true)
                }
                if (rule != null) {
                  TelegramApiClient.sendMessage(token, upd.chatId, rule.payloadText)
                  repository.appendBotLog(bot.id, bot.ownerId, "ok", "automation", "Triggered '${rule.title}' for ${upd.chatId}")
                  handled = true
                }
              }

              // 5) Fallback message
              if (!handled && upd.callbackQueryId != null) {
                TelegramApiClient.answerCallbackQuery(token, upd.callbackQueryId, "Received: ${upd.callbackData.orEmpty()}")
              } else if (!handled && msgText.isNotEmpty() && !bot.fallbackMessage.isNullOrBlank()) {
                TelegramApiClient.sendMessage(token, upd.chatId, bot.fallbackMessage)
              }
            }
          }
          delay(1200)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          repository.appendBotLog(bot.id, bot.ownerId, "error", "polling", e.localizedMessage ?: "Runtime error")
          delay(4000)
        }
      }
    }
    activeJobs[bot.id] = job
    return Result.success("Running active polling for @${me.data.username}")
  }

  suspend fun stopBot(bot: BotRecord): Result<String> {
    stopPollingJob(bot.id)
    val token = TokenCryptoManager.decrypt(bot.encryptedToken, bot.tokenIv)
    if (token != null && bot.executionMode == "webhook") {
      TelegramApiClient.deleteWebhook(token)
    }
    repository.updateBotFields(bot.id, mapOf("status" to "stopped"))
    repository.appendBotLog(bot.id, bot.ownerId, "info", "runtime", "Stopped bot @${bot.username}.")
    return Result.success("Stopped @${bot.username}")
  }

  suspend fun restartBot(bot: BotRecord): Result<String> {
    stopBot(bot)
    delay(400)
    return startBot(bot)
  }

  private fun stopPollingJob(botId: String) {
    activeJobs.remove(botId)?.cancel()
  }

  fun shutdownAll() {
    activeJobs.values.forEach { it.cancel() }
    activeJobs.clear()
  }
}
