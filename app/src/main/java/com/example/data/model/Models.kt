package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SUPER_ADMIN_EMAIL = "mr.shipon6245@gmail.com"

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val photoUrl: String? = null,
  val status: String = "active",
  val preferredLanguage: String = "en",
  val themeMode: String = "dark",
  val notificationsEnabled: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
  @DocumentId val id: String = "global",
  val appName: String = "Easy Bot Manager",
  val welcomeHeadline: String = "Command every Telegram bot from one workspace",
  val welcomeSubtitle: String = "Real Bot API verification, PHP code editor, automations, and isolated bot databases.",
  val accentPreset: String = "cyan",
  val announcement: String = "",
  val maintenanceMode: Boolean = false,
  val appVersion: String = "1.0.0",
  val logoUrl: String? = null,
  val updatedBy: String? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotRecord(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val name: String = "",
  val username: String = "",
  val description: String? = null,
  val maskedToken: String = "",
  val encryptedToken: String = "",
  val tokenIv: String = "",
  val telegramBotId: Long? = null,
  val status: String = "stopped",
  val executionMode: String = "polling",
  val webhookUrl: String? = null,
  val welcomeMessage: String? = null,
  val helpMessage: String? = null,
  val fallbackMessage: String? = null,
  val userRegistrationEnabled: Boolean = true,
  val referralEnabled: Boolean = false,
  val lastError: String? = null,
  val userCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotCode(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val fileName: String = "bot.php",
  val content: String = "",
  val language: String = "php",
  val lastSyntaxStatus: String = "unchecked",
  val lastSyntaxMessage: String? = null,
  val version: Long = 1L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotBackup(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val fileName: String = "bot.php",
  val content: String = "",
  val note: String? = null,
  val version: Long = 1L,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotCommand(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val command: String = "/start",
  val description: String = "",
  val responseText: String = "",
  val enabled: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotKeyboard(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val name: String = "",
  val triggerCommand: String = "/menu",
  val messageText: String = "",
  val rowsJson: String = "[]",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotAutomation(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val kind: String = "auto_reply",
  val title: String = "",
  val triggerText: String? = null,
  val payloadText: String = "",
  val scheduleTime: String? = null,
  val enabled: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotFile(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val path: String = "",
  val name: String = "",
  val folder: String = "/",
  val entryType: String = "file",
  val mimeType: String = "text/x-php",
  val content: String = "",
  val sizeBytes: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotUserRecord(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val telegramUserId: Long = 0L,
  val username: String? = null,
  val firstName: String = "",
  val lastName: String? = null,
  val referralCode: String? = null,
  val referredBy: String? = null,
  val messageCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotDbTable(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val tableName: String = "",
  val columns: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotDbRecord(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val tableId: String = "",
  val tableName: String = "",
  val fields: Map<String, Any?> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BotLog(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val botId: String = "",
  val level: String = "info",
  val source: String = "system",
  val message: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val body: String = "",
  val kind: String = "info",
  val read: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
  @DocumentId val id: String = "",
  val actorId: String = "",
  val actorEmail: String = "",
  val action: String = "",
  val targetType: String = "",
  val targetId: String = "",
  val summary: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class InlineKeyboardButtonItem(
  val text: String,
  val callbackData: String = "",
  val url: String = "",
)
