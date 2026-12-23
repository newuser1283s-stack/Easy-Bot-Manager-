package com.example.data.telegram

import com.example.core.security.TokenCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TelegramBotInfo(
  val id: Long,
  val firstName: String,
  val username: String,
  val canJoinGroups: Boolean,
  val supportsInlineQueries: Boolean,
)

data class TelegramWebhookInfo(
  val url: String,
  val pendingUpdateCount: Int,
  val lastErrorMessage: String?,
)

data class TelegramUpdate(
  val updateId: Long,
  val chatId: Long,
  val userId: Long,
  val firstName: String,
  val lastName: String?,
  val username: String?,
  val messageId: Long?,
  val text: String?,
  val callbackQueryId: String?,
  val callbackData: String?,
)

data class TelegramResult<T>(
  val ok: Boolean,
  val data: T? = null,
  val errorDescription: String? = null,
)

/**
 * Real Telegram Bot API client over HTTPS (https://api.telegram.org).
 * Bot tokens are never logged and are redacted from all error descriptions.
 */
object TelegramApiClient {
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val client: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .build()

  private fun endpoint(token: String, method: String): String =
    "https://api.telegram.org/bot${token.trim()}/$method"

  private suspend fun getJson(token: String, method: String): TelegramResult<JSONObject> =
    withContext(Dispatchers.IO) {
      try {
        val request = Request.Builder()
          .url(endpoint(token, method))
          .get()
          .build()
        client.newCall(request).execute().use { response ->
          val body = response.body?.string().orEmpty()
          val json = JSONObject(body)
          if (json.optBoolean("ok", false)) {
            TelegramResult(ok = true, data = json)
          } else {
            val rawErr = json.optString("description", "Telegram API error (${response.code})")
            TelegramResult(ok = false, errorDescription = TokenCryptoManager.redactToken(rawErr, token))
          }
        }
      } catch (e: Exception) {
        val rawErr = e.localizedMessage ?: "Network error contacting Telegram Bot API"
        TelegramResult(ok = false, errorDescription = TokenCryptoManager.redactToken(rawErr, token))
      }
    }

  private suspend fun postJson(
    token: String,
    method: String,
    payload: JSONObject,
  ): TelegramResult<JSONObject> = withContext(Dispatchers.IO) {
    try {
      val request = Request.Builder()
        .url(endpoint(token, method))
        .post(payload.toString().toRequestBody(jsonMediaType))
        .build()
      client.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        val json = JSONObject(body)
        if (json.optBoolean("ok", false)) {
          TelegramResult(ok = true, data = json)
        } else {
          val rawErr = json.optString("description", "Telegram API error (${response.code})")
          TelegramResult(ok = false, errorDescription = TokenCryptoManager.redactToken(rawErr, token))
        }
      }
    } catch (e: Exception) {
      val rawErr = e.localizedMessage ?: "Network error contacting Telegram Bot API"
      TelegramResult(ok = false, errorDescription = TokenCryptoManager.redactToken(rawErr, token))
    }
  }

  suspend fun getMe(token: String): TelegramResult<TelegramBotInfo> {
    if (!TokenCryptoManager.isLikelyTelegramToken(token)) {
      return TelegramResult(ok = false, errorDescription = "Invalid token format. Expected format: 123456789:ABCdef...")
    }
    val res = getJson(token, "getMe")
    if (!res.ok || res.data == null) return TelegramResult(false, errorDescription = res.errorDescription)
    val obj = res.data.optJSONObject("result")
      ?: return TelegramResult(false, errorDescription = "Malformed getMe response")
    return TelegramResult(
      ok = true,
      data = TelegramBotInfo(
        id = obj.optLong("id"),
        firstName = obj.optString("first_name"),
        username = obj.optString("username"),
        canJoinGroups = obj.optBoolean("can_join_groups", false),
        supportsInlineQueries = obj.optBoolean("supports_inline_queries", false),
      ),
    )
  }

  suspend fun getWebhookInfo(token: String): TelegramResult<TelegramWebhookInfo> {
    val res = getJson(token, "getWebhookInfo")
    if (!res.ok || res.data == null) return TelegramResult(false, errorDescription = res.errorDescription)
    val obj = res.data.optJSONObject("result")
      ?: return TelegramResult(false, errorDescription = "Malformed getWebhookInfo response")
    return TelegramResult(
      ok = true,
      data = TelegramWebhookInfo(
        url = obj.optString("url", ""),
        pendingUpdateCount = obj.optInt("pending_update_count", 0),
        lastErrorMessage = obj.optString("last_error_message").takeIf { it.isNotBlank() },
      ),
    )
  }

  suspend fun setWebhook(token: String, webhookUrl: String): TelegramResult<Boolean> {
    if (!TokenCryptoManager.isValidHttpsWebhookUrl(webhookUrl)) {
      return TelegramResult(false, errorDescription = "Webhook URL must be a public HTTPS URL.")
    }
    val payload = JSONObject().apply {
      put("url", webhookUrl.trim())
      put("allowed_updates", JSONArray(listOf("message", "callback_query")))
    }
    val res = postJson(token, "setWebhook", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun deleteWebhook(token: String): TelegramResult<Boolean> {
    val payload = JSONObject().apply { put("drop_pending_updates", false) }
    val res = postJson(token, "deleteWebhook", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun getUpdates(token: String, offset: Long, timeoutSeconds: Int = 10): TelegramResult<List<TelegramUpdate>> {
    val payload = JSONObject().apply {
      put("offset", offset)
      put("timeout", timeoutSeconds)
      put("allowed_updates", JSONArray(listOf("message", "callback_query")))
    }
    val res = postJson(token, "getUpdates", payload)
    if (!res.ok || res.data == null) return TelegramResult(false, errorDescription = res.errorDescription)
    val arr = res.data.optJSONArray("result") ?: JSONArray()
    val updates = mutableListOf<TelegramUpdate>()
    for (i in 0 until arr.length()) {
      val item = arr.optJSONObject(i) ?: continue
      val updateId = item.optLong("update_id")
      val msg = item.optJSONObject("message")
      val cb = item.optJSONObject("callback_query")
      if (msg != null) {
        val chat = msg.optJSONObject("chat") ?: continue
        val from = msg.optJSONObject("from")
        updates.add(
          TelegramUpdate(
            updateId = updateId,
            chatId = chat.optLong("id"),
            userId = from?.optLong("id") ?: chat.optLong("id"),
            firstName = from?.optString("first_name", "User") ?: "User",
            lastName = from?.optString("last_name")?.takeIf { it.isNotBlank() },
            username = from?.optString("username")?.takeIf { it.isNotBlank() },
            messageId = msg.optLong("message_id"),
            text = msg.optString("text").takeIf { it.isNotBlank() },
            callbackQueryId = null,
            callbackData = null,
          )
        )
      } else if (cb != null) {
        val from = cb.optJSONObject("from") ?: continue
        val cbMsg = cb.optJSONObject("message")
        val chatId = cbMsg?.optJSONObject("chat")?.optLong("id") ?: from.optLong("id")
        updates.add(
          TelegramUpdate(
            updateId = updateId,
            chatId = chatId,
            userId = from.optLong("id"),
            firstName = from.optString("first_name", "User"),
            lastName = from.optString("last_name")?.takeIf { it.isNotBlank() },
            username = from.optString("username")?.takeIf { it.isNotBlank() },
            messageId = cbMsg?.optLong("message_id"),
            text = null,
            callbackQueryId = cb.optString("id"),
            callbackData = cb.optString("data"),
          )
        )
      }
    }
    return TelegramResult(ok = true, data = updates)
  }

  suspend fun sendMessage(
    token: String,
    chatId: Long,
    text: String,
    inlineKeyboardJson: String? = null,
    parseMode: String? = "HTML",
  ): TelegramResult<Long> {
    val payload = JSONObject().apply {
      put("chat_id", chatId)
      put("text", text)
      if (!parseMode.isNullOrBlank()) put("parse_mode", parseMode)
      if (!inlineKeyboardJson.isNullOrBlank()) {
        try {
          val rows = JSONArray(inlineKeyboardJson)
          if (rows.length() > 0) {
            put("reply_markup", JSONObject().put("inline_keyboard", rows))
          }
        } catch (_: Exception) {
          // Ignore invalid markup JSON
        }
      }
    }
    val res = postJson(token, "sendMessage", payload)
    val msgId = res.data?.optJSONObject("result")?.optLong("message_id")
    return TelegramResult(res.ok, msgId, res.errorDescription)
  }

  suspend fun sendPhoto(
    token: String,
    chatId: Long,
    photoUrl: String,
    caption: String? = null,
  ): TelegramResult<Boolean> {
    if (!TokenCryptoManager.isValidSafeUrl(photoUrl)) {
      return TelegramResult(false, errorDescription = "Photo URL must use http or https.")
    }
    val payload = JSONObject().apply {
      put("chat_id", chatId)
      put("photo", photoUrl)
      if (!caption.isNullOrBlank()) put("caption", caption)
    }
    val res = postJson(token, "sendPhoto", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun sendDocument(
    token: String,
    chatId: Long,
    documentUrl: String,
    caption: String? = null,
  ): TelegramResult<Boolean> {
    if (!TokenCryptoManager.isValidSafeUrl(documentUrl)) {
      return TelegramResult(false, errorDescription = "Document URL must use http or https.")
    }
    val payload = JSONObject().apply {
      put("chat_id", chatId)
      put("document", documentUrl)
      if (!caption.isNullOrBlank()) put("caption", caption)
    }
    val res = postJson(token, "sendDocument", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun editMessageText(
    token: String,
    chatId: Long,
    messageId: Long,
    text: String,
  ): TelegramResult<Boolean> {
    val payload = JSONObject().apply {
      put("chat_id", chatId)
      put("message_id", messageId)
      put("text", text)
    }
    val res = postJson(token, "editMessageText", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun answerCallbackQuery(
    token: String,
    callbackQueryId: String,
    text: String = "",
    showAlert: Boolean = false,
  ): TelegramResult<Boolean> {
    val payload = JSONObject().apply {
      put("callback_query_id", callbackQueryId)
      if (text.isNotBlank()) put("text", text)
      put("show_alert", showAlert)
    }
    val res = postJson(token, "answerCallbackQuery", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun deleteMessage(token: String, chatId: Long, messageId: Long): TelegramResult<Boolean> {
    val payload = JSONObject().apply {
      put("chat_id", chatId)
      put("message_id", messageId)
    }
    val res = postJson(token, "deleteMessage", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }

  suspend fun setMyCommands(token: String, commands: List<Pair<String, String>>): TelegramResult<Boolean> {
    val arr = JSONArray()
    commands.forEach { (cmd, desc) ->
      val cleanCmd = cmd.trim().trimStart('/').lowercase().replace(Regex("[^a-z0-9_]"), "")
      if (cleanCmd.isNotEmpty()) {
        arr.put(JSONObject().put("command", cleanCmd).put("description", desc.ifBlank { "Bot command" }.take(256)))
      }
    }
    val payload = JSONObject().put("commands", arr)
    val res = postJson(token, "setMyCommands", payload)
    return TelegramResult(res.ok, res.ok, res.errorDescription)
  }
}
