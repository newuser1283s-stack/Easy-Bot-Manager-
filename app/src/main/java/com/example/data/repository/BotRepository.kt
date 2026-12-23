package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.security.OperationType
import com.example.core.security.TokenCryptoManager
import com.example.core.security.handleFirestoreError
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.BotAutomation
import com.example.data.model.BotBackup
import com.example.data.model.BotCode
import com.example.data.model.BotCommand
import com.example.data.model.BotDbRecord
import com.example.data.model.BotDbTable
import com.example.data.model.BotFile
import com.example.data.model.BotKeyboard
import com.example.data.model.BotLog
import com.example.data.model.BotRecord
import com.example.data.model.BotUserRecord
import com.example.data.model.NotificationItem
import com.example.data.model.SUPER_ADMIN_EMAIL
import com.example.data.model.UserProfile
import com.example.data.php.PhpBotEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BotRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun isCurrentUserAdmin(): Boolean {
    val user = auth.currentUser ?: return false
    return user.isEmailVerified && user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
  }

  private fun <T> Flow<T>.guardStream(path: String, ownerUid: String): Flow<T> = catch { error ->
    val fsErr = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (fsErr == null && error is CancellationException) throw error
    val toLog = fsErr ?: (error as? Exception)
    if (toLog != null && auth.currentUser?.uid == ownerUid) {
      handleFirestoreError(toLog, OperationType.LIST, path)
    }
    throw error
  }

  private suspend fun safeWrite(
    op: OperationType,
    path: String,
    block: suspend () -> Unit,
  ): Result<Unit> = try {
    requireUserId()
    block()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, op, path)
    Result.failure(e)
  }

  // --- User Profile ---
  suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
    val uid = user.uid
    val path = "users/$uid"
    return safeWrite(OperationType.WRITE, path) {
      val ref = db.collection("users").document(uid)
      val snap = ref.get().await()
      if (!snap.exists()) {
        val payload = mapOf(
          "userId" to uid,
          "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore('@') ?: "Bot Builder").take(120),
          "email" to (user.email ?: "user@example.com").take(200),
          "photoUrl" to user.photoUrl?.toString()?.take(1000),
          "status" to "active",
          "preferredLanguage" to "en",
          "themeMode" to "dark",
          "notificationsEnabled" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        ref.set(payload).await()
      }
    }
  }

  fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> = flow {
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid).snapshots()
        .map { it.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
        .guardStream(path, uid)
    )
  }

  suspend fun updateUserPreferences(
    uid: String,
    displayName: String? = null,
    preferredLanguage: String? = null,
    themeMode: String? = null,
    notificationsEnabled: Boolean? = null,
  ): Result<Unit> = safeWrite(OperationType.UPDATE, "users/$uid") {
    val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
    if (displayName != null && displayName.isNotBlank()) updates["displayName"] = displayName.trim().take(120)
    if (preferredLanguage != null && preferredLanguage in listOf("en", "bn")) updates["preferredLanguage"] = preferredLanguage
    if (themeMode != null && themeMode in listOf("dark", "light", "system")) updates["themeMode"] = themeMode
    if (notificationsEnabled != null) updates["notificationsEnabled"] = notificationsEnabled
    db.collection("users").document(uid).update(updates).await()
  }

  // --- App Settings ---
  fun observeAppSettings(uid: String): Flow<AppSettings> = flow {
    emitAll(
      db.collection("app_settings").document("global").snapshots()
        .map { it.toObject(AppSettings::class.java, ServerTimestampBehavior.ESTIMATE) ?: AppSettings() }
        .guardStream("app_settings/global", uid)
    )
  }

  suspend fun saveAppSettings(settings: AppSettings): Result<Unit> =
    safeWrite(OperationType.WRITE, "app_settings/global") {
      val actor = auth.currentUser?.email ?: ""
      val payload = mapOf(
        "appName" to settings.appName.trim().take(60).ifBlank { "Easy Bot Manager" },
        "welcomeHeadline" to settings.welcomeHeadline.trim().take(160).ifBlank { "Easy Bot Manager" },
        "welcomeSubtitle" to settings.welcomeSubtitle.trim().take(400),
        "accentPreset" to settings.accentPreset.takeIf { it in listOf("cyan", "indigo", "emerald", "violet", "amber") }.orEmpty().ifBlank { "cyan" },
        "announcement" to settings.announcement.trim().take(500),
        "maintenanceMode" to settings.maintenanceMode,
        "appVersion" to settings.appVersion.trim().take(32).ifBlank { "1.0.0" },
        "logoUrl" to settings.logoUrl?.takeIf { it.isNotBlank() }?.take(1000),
        "updatedBy" to actor.take(200),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      db.collection("app_settings").document("global").set(payload).await()
      writeAudit("update_app_settings", "app_settings", "global", "Updated app settings: ${settings.appName}")
    }

  // --- Bots ---
  fun observeMyBots(uid: String): Flow<List<BotRecord>> = flow {
    emitAll(
      db.collection("bots")
        .whereEqualTo("ownerId", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(BotRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .guardStream("bots", uid)
    )
  }

  suspend fun createBot(
    name: String,
    username: String,
    description: String,
    rawToken: String,
    telegramBotId: Long?,
  ): Result<String> {
    val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
    val docRef = db.collection("bots").document()
    return try {
      val encrypted = TokenCryptoManager.encrypt(rawToken)
      val cleanUsername = username.trim().trimStart('@').take(80)
      val payload = mutableMapOf<String, Any>(
        "ownerId" to uid,
        "name" to name.trim().take(100),
        "username" to cleanUsername,
        "maskedToken" to encrypted.maskedToken,
        "encryptedToken" to encrypted.encryptedToken,
        "tokenIv" to encrypted.tokenIv,
        "status" to "stopped",
        "executionMode" to "polling",
        "welcomeMessage" to "স্বাগতম! Easy Bot Manager-এ আপনাকে স্বাগতম।",
        "helpMessage" to "Send /start to begin or /help for available commands.",
        "fallbackMessage" to "",
        "userRegistrationEnabled" to true,
        "referralEnabled" to false,
        "userCount" to 0L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (description.isNotBlank()) payload["description"] = description.trim().take(600)
      if (telegramBotId != null) payload["telegramBotId"] = telegramBotId
      docRef.set(payload).await()

      // Seed default PHP bot script and starter /start command
      val codeRef = docRef.collection("code").document("main_php")
      codeRef.set(
        mapOf(
          "ownerId" to uid,
          "botId" to docRef.id,
          "fileName" to "bot.php",
          "content" to PhpBotEngine.DEFAULT_BOT_CODE,
          "language" to "php",
          "lastSyntaxStatus" to "valid",
          "lastSyntaxMessage" to "Syntax OK — No syntax or security issues detected.",
          "version" to 1L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      docRef.collection("files").document("bot_php_file").set(
        mapOf(
          "ownerId" to uid,
          "botId" to docRef.id,
          "path" to "bot.php",
          "name" to "bot.php",
          "folder" to "/",
          "entryType" to "file",
          "mimeType" to "text/x-php",
          "content" to PhpBotEngine.DEFAULT_BOT_CODE,
          "sizeBytes" to PhpBotEngine.DEFAULT_BOT_CODE.toByteArray().size.toLong(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      docRef.collection("commands").document("cmd_start").set(
        mapOf(
          "ownerId" to uid,
          "botId" to docRef.id,
          "command" to "/start",
          "description" to "Welcome message",
          "responseText" to "স্বাগতম! Easy Bot Manager-এ আপনাকে স্বাগতম।",
          "enabled" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      appendBotLog(docRef.id, uid, "ok", "setup", "Bot @$cleanUsername verified with Telegram API and created.")
      writeAudit("create_bot", "bot", docRef.id, "Created bot @$cleanUsername")
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateBotFields(botId: String, updates: Map<String, Any?>): Result<Unit> =
    safeWrite(OperationType.UPDATE, "bots/$botId") {
      val clean = updates.filterValues { it != null }.toMutableMap()
      clean["updatedAt"] = FieldValue.serverTimestamp()
      db.collection("bots").document(botId).update(clean).await()
    }

  suspend fun rotateBotToken(botId: String, rawToken: String, telegramBotId: Long?, username: String): Result<Unit> =
    safeWrite(OperationType.UPDATE, "bots/$botId") {
      val enc = TokenCryptoManager.encrypt(rawToken)
      val updates = mutableMapOf<String, Any>(
        "maskedToken" to enc.maskedToken,
        "encryptedToken" to enc.encryptedToken,
        "tokenIv" to enc.tokenIv,
        "username" to username.trim().trimStart('@').take(80),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (telegramBotId != null) updates["telegramBotId"] = telegramBotId
      db.collection("bots").document(botId).update(updates).await()
      writeAudit("rotate_token", "bot", botId, "Rotated encrypted token for @$username")
    }

  suspend fun deleteBot(botId: String, botUsername: String): Result<Unit> =
    safeWrite(OperationType.DELETE, "bots/$botId") {
      db.collection("bots").document(botId).delete().await()
      writeAudit("delete_bot", "bot", botId, "Deleted bot @$botUsername")
    }

  // --- PHP Code & Backups ---
  fun observeBotCode(botId: String, ownerUid: String): Flow<BotCode?> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("code")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotCode::class.java, ServerTimestampBehavior.ESTIMATE).firstOrNull() }
        .guardStream("bots/$botId/code", ownerUid)
    )
  }

  fun observeBotBackups(botId: String, ownerUid: String): Flow<List<BotBackup>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("backups")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(BotBackup::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.version }
        }
        .guardStream("bots/$botId/backups", ownerUid)
    )
  }

  suspend fun saveBotCode(
    botId: String,
    ownerUid: String,
    existingDocId: String?,
    fileName: String,
    content: String,
    syntaxStatus: String,
    syntaxMessage: String,
    currentVersion: Long,
    createBackupNote: String? = null,
  ): Result<Unit> = safeWrite(OperationType.WRITE, "bots/$botId/code") {
    val codeId = existingDocId?.takeIf { it.isNotBlank() } ?: "main_php"
    val ref = db.collection("bots").document(botId).collection("code").document(codeId)
    val nextVersion = currentVersion + 1L
    val snap = ref.get().await()
    if (snap.exists()) {
      ref.update(
        mapOf(
          "fileName" to fileName.trim().take(120).ifBlank { "bot.php" },
          "content" to content.take(200000),
          "language" to "php",
          "lastSyntaxStatus" to syntaxStatus,
          "lastSyntaxMessage" to syntaxMessage.take(1000),
          "version" to nextVersion,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } else {
      ref.set(
        mapOf(
          "ownerId" to ownerUid,
          "botId" to botId,
          "fileName" to fileName.trim().take(120).ifBlank { "bot.php" },
          "content" to content.take(200000),
          "language" to "php",
          "lastSyntaxStatus" to syntaxStatus,
          "lastSyntaxMessage" to syntaxMessage.take(1000),
          "version" to 1L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }

    if (createBackupNote != null) {
      db.collection("bots").document(botId).collection("backups").document().set(
        mapOf(
          "ownerId" to ownerUid,
          "botId" to botId,
          "fileName" to fileName.trim().take(120).ifBlank { "bot.php" },
          "content" to content.take(200000),
          "note" to createBackupNote.take(300),
          "version" to nextVersion,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }
    appendBotLog(botId, ownerUid, if (syntaxStatus == "valid") "ok" else "warn", "php_editor", "Saved $fileName (v$nextVersion) — $syntaxStatus")
  }

  // --- Commands ---
  fun observeCommands(botId: String, ownerUid: String): Flow<List<BotCommand>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("commands")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotCommand::class.java, ServerTimestampBehavior.ESTIMATE).sortedBy { it.command } }
        .guardStream("bots/$botId/commands", ownerUid)
    )
  }

  suspend fun saveCommand(botId: String, ownerUid: String, cmdId: String?, command: String, description: String, responseText: String, enabled: Boolean): Result<Unit> =
    safeWrite(OperationType.WRITE, "bots/$botId/commands") {
      val cleanCmd = "/" + command.trim().trimStart('/').lowercase().replace(Regex("[^a-z0-9_]"), "").take(32)
      val col = db.collection("bots").document(botId).collection("commands")
      if (cmdId.isNullOrBlank()) {
        col.document().set(
          mapOf(
            "ownerId" to ownerUid,
            "botId" to botId,
            "command" to cleanCmd,
            "description" to description.trim().take(256),
            "responseText" to responseText.trim().take(4096),
            "enabled" to enabled,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        col.document(cmdId).update(
          mapOf(
            "command" to cleanCmd,
            "description" to description.trim().take(256),
            "responseText" to responseText.trim().take(4096),
            "enabled" to enabled,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }

  suspend fun deleteSubDoc(botId: String, subcollection: String, docId: String): Result<Unit> =
    safeWrite(OperationType.DELETE, "bots/$botId/$subcollection/$docId") {
      db.collection("bots").document(botId).collection(subcollection).document(docId).delete().await()
    }

  // --- Keyboards ---
  fun observeKeyboards(botId: String, ownerUid: String): Flow<List<BotKeyboard>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("keyboards")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotKeyboard::class.java, ServerTimestampBehavior.ESTIMATE).sortedBy { it.name } }
        .guardStream("bots/$botId/keyboards", ownerUid)
    )
  }

  suspend fun saveKeyboard(botId: String, ownerUid: String, name: String, triggerCommand: String, messageText: String, rowsJson: String): Result<Unit> =
    safeWrite(OperationType.CREATE, "bots/$botId/keyboards") {
      db.collection("bots").document(botId).collection("keyboards").document().set(
        mapOf(
          "ownerId" to ownerUid,
          "botId" to botId,
          "name" to name.trim().take(100),
          "triggerCommand" to triggerCommand.trim().ifBlank { "/menu" }.take(40),
          "messageText" to messageText.trim().take(4096),
          "rowsJson" to rowsJson.take(20000),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }

  // --- Automations ---
  fun observeAutomations(botId: String, ownerUid: String): Flow<List<BotAutomation>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("automations")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotAutomation::class.java, ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.seconds ?: 0L } }
        .guardStream("bots/$botId/automations", ownerUid)
    )
  }

  suspend fun saveAutomation(
    botId: String,
    ownerUid: String,
    kind: String,
    title: String,
    triggerText: String?,
    payloadText: String,
    scheduleTime: String?,
    enabled: Boolean = true,
  ): Result<Unit> = safeWrite(OperationType.CREATE, "bots/$botId/automations") {
    val payload = mutableMapOf<String, Any>(
      "ownerId" to ownerUid,
      "botId" to botId,
      "kind" to kind,
      "title" to title.trim().take(120),
      "payloadText" to payloadText.trim().take(4096),
      "enabled" to enabled,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (!triggerText.isNullOrBlank()) payload["triggerText"] = triggerText.trim().take(200)
    if (!scheduleTime.isNullOrBlank()) payload["scheduleTime"] = scheduleTime.trim().take(80)
    db.collection("bots").document(botId).collection("automations").document().set(payload).await()
  }

  suspend fun toggleAutomation(botId: String, automationId: String, enabled: Boolean): Result<Unit> =
    safeWrite(OperationType.UPDATE, "bots/$botId/automations/$automationId") {
      db.collection("bots").document(botId).collection("automations").document(automationId)
        .update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
    }

  // --- Virtual File Manager ---
  fun observeFiles(botId: String, ownerUid: String): Flow<List<BotFile>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("files")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotFile::class.java, ServerTimestampBehavior.ESTIMATE).sortedWith(compareBy({ it.entryType != "folder" }, { it.path })) }
        .guardStream("bots/$botId/files", ownerUid)
    )
  }

  suspend fun saveBotFile(
    botId: String,
    ownerUid: String,
    existingId: String?,
    rawPath: String,
    entryType: String,
    mimeType: String,
    content: String,
  ): Result<Unit> {
    val safePath = TokenCryptoManager.sanitizeRelativePath(rawPath)
      ?: return Result.failure(IllegalArgumentException("Invalid file path. Path traversal is blocked."))
    val name = safePath.substringAfterLast('/')
    val folder = if (safePath.contains('/')) "/" + safePath.substringBeforeLast('/') else "/"
    return safeWrite(OperationType.WRITE, "bots/$botId/files") {
      val col = db.collection("bots").document(botId).collection("files")
      val safeContent = content.take(200000)
      if (existingId.isNullOrBlank()) {
        col.document().set(
          mapOf(
            "ownerId" to ownerUid,
            "botId" to botId,
            "path" to safePath.take(300),
            "name" to name.take(120),
            "folder" to folder.take(240),
            "entryType" to entryType,
            "mimeType" to mimeType.take(120),
            "content" to safeContent,
            "sizeBytes" to safeContent.toByteArray().size.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        col.document(existingId).update(
          mapOf(
            "path" to safePath.take(300),
            "name" to name.take(120),
            "folder" to folder.take(240),
            "entryType" to entryType,
            "mimeType" to mimeType.take(120),
            "content" to safeContent,
            "sizeBytes" to safeContent.toByteArray().size.toLong(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
  }

  // --- Bot Users & Custom Database ---
  fun observeBotUsers(botId: String, ownerUid: String): Flow<List<BotUserRecord>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("bot_users")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotUserRecord::class.java, ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.updatedAt?.seconds ?: 0L } }
        .guardStream("bots/$botId/bot_users", ownerUid)
    )
  }

  suspend fun upsertTelegramBotUser(
    botId: String,
    ownerUid: String,
    tgUserId: Long,
    firstName: String,
    lastName: String?,
    username: String?,
    referredBy: String?,
  ): Result<Unit> = safeWrite(OperationType.WRITE, "bots/$botId/bot_users/u_$tgUserId") {
    val ref = db.collection("bots").document(botId).collection("bot_users").document("u_$tgUserId")
    val snap = ref.get().await()
    if (!snap.exists()) {
      val payload = mutableMapOf<String, Any>(
        "ownerId" to ownerUid,
        "botId" to botId,
        "telegramUserId" to tgUserId,
        "firstName" to firstName.take(120),
        "referralCode" to "REF$tgUserId",
        "messageCount" to 1L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!lastName.isNullOrBlank()) payload["lastName"] = lastName.take(120)
      if (!username.isNullOrBlank()) payload["username"] = username.take(100)
      if (!referredBy.isNullOrBlank()) payload["referredBy"] = referredBy.take(64)
      ref.set(payload).await()
      db.collection("bots").document(botId).update(
        mapOf("userCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
      ).await()
    } else {
      ref.update(
        mapOf(
          "firstName" to firstName.take(120),
          "messageCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }
  }

  fun observeDbTables(botId: String, ownerUid: String): Flow<List<BotDbTable>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("db_tables")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotDbTable::class.java, ServerTimestampBehavior.ESTIMATE).sortedBy { it.tableName } }
        .guardStream("bots/$botId/db_tables", ownerUid)
    )
  }

  suspend fun createDbTable(botId: String, ownerUid: String, tableName: String, columns: List<String>): Result<Unit> =
    safeWrite(OperationType.CREATE, "bots/$botId/db_tables") {
      val cleanName = tableName.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_").take(64)
      val cleanCols = columns.map { it.trim().replace(Regex("[^a-zA-Z0-9_]"), "_").take(40) }.filter { it.isNotBlank() }.take(20)
      require(cleanName.isNotBlank() && cleanCols.isNotEmpty()) { "Table name and at least one column required." }
      db.collection("bots").document(botId).collection("db_tables").document().set(
        mapOf(
          "ownerId" to ownerUid,
          "botId" to botId,
          "tableName" to cleanName,
          "columns" to cleanCols,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }

  fun observeDbRecords(botId: String, ownerUid: String): Flow<List<BotDbRecord>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("db_records")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap -> snap.toObjects(BotDbRecord::class.java, ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.seconds ?: 0L } }
        .guardStream("bots/$botId/db_records", ownerUid)
    )
  }

  suspend fun saveDbRecord(botId: String, ownerUid: String, recordId: String?, tableId: String, tableName: String, fields: Map<String, String>): Result<Unit> =
    safeWrite(OperationType.WRITE, "bots/$botId/db_records") {
      val col = db.collection("bots").document(botId).collection("db_records")
      if (recordId.isNullOrBlank()) {
        col.document().set(
          mapOf(
            "ownerId" to ownerUid,
            "botId" to botId,
            "tableId" to tableId,
            "tableName" to tableName,
            "fields" to fields,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        col.document(recordId).update(
          mapOf("fields" to fields, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
      }
    }

  // --- Logs ---
  fun observeBotLogs(botId: String, ownerUid: String): Flow<List<BotLog>> = flow {
    emitAll(
      db.collection("bots").document(botId).collection("logs")
        .whereEqualTo("ownerId", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(BotLog::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
            .take(150)
        }
        .guardStream("bots/$botId/logs", ownerUid)
    )
  }

  suspend fun appendBotLog(botId: String, ownerUid: String, level: String, source: String, message: String): Result<Unit> =
    safeWrite(OperationType.CREATE, "bots/$botId/logs") {
      db.collection("bots").document(botId).collection("logs").document().set(
        mapOf(
          "ownerId" to ownerUid,
          "botId" to botId,
          "level" to level.takeIf { it in listOf("info", "warn", "error", "ok") }.orEmpty().ifBlank { "info" },
          "source" to source.take(80).ifBlank { "system" },
          "message" to message.take(2000).ifBlank { "log" },
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }

  suspend fun clearBotLogs(botId: String, ownerUid: String): Result<Unit> =
    safeWrite(OperationType.DELETE, "bots/$botId/logs") {
      val docs = db.collection("bots").document(botId).collection("logs")
        .whereEqualTo("ownerId", ownerUid)
        .get()
        .await()
      val batch = db.batch()
      docs.documents.forEach { batch.delete(it.reference) }
      batch.commit().await()
    }

  // --- Notifications & Audit Logs ---
  fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
    emitAll(
      db.collection("notifications")
        .whereEqualTo("userId", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(NotificationItem::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .guardStream("notifications", uid)
    )
  }

  fun observeMyAuditLogs(uid: String): Flow<List<AuditLog>> = flow {
    val q: Query = if (isCurrentUserAdmin()) {
      db.collection("audit_logs")
    } else {
      db.collection("audit_logs").whereEqualTo("actorId", uid)
    }
    emitAll(
      q.snapshots()
        .map { snap ->
          snap.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
            .take(80)
        }
        .guardStream("audit_logs", uid)
    )
  }

  suspend fun writeAudit(action: String, targetType: String, targetId: String, summary: String): Result<Unit> =
    safeWrite(OperationType.CREATE, "audit_logs") {
      val user = auth.currentUser ?: return@safeWrite
      db.collection("audit_logs").document().set(
        mapOf(
          "actorId" to user.uid,
          "actorEmail" to (user.email ?: "").take(200),
          "action" to action.take(80),
          "targetType" to targetType.take(60),
          "targetId" to targetId.take(128),
          "summary" to summary.take(500),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    }

  // --- Super Admin Queries ---
  fun observeAllUsersAdmin(uid: String): Flow<List<UserProfile>> = flow {
    emitAll(
      db.collection("users").snapshots()
        .map { snap -> snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.seconds ?: 0L } }
        .guardStream("users", uid)
    )
  }

  fun observeAllBotsAdmin(uid: String): Flow<List<BotRecord>> = flow {
    emitAll(
      db.collection("bots").snapshots()
        .map { snap -> snap.toObjects(BotRecord::class.java, ServerTimestampBehavior.ESTIMATE).sortedByDescending { it.createdAt?.seconds ?: 0L } }
        .guardStream("bots", uid)
    )
  }

  suspend fun adminSetUserStatus(targetUid: String, status: String): Result<Unit> =
    safeWrite(OperationType.UPDATE, "users/$targetUid") {
      db.collection("users").document(targetUid).update(
        mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
      ).await()
      writeAudit("admin_user_$status", "user", targetUid, "Set user $targetUid status to $status")
    }

  suspend fun adminDeleteUserDoc(targetUid: String): Result<Unit> =
    safeWrite(OperationType.DELETE, "users/$targetUid") {
      db.collection("users").document(targetUid).delete().await()
      writeAudit("admin_delete_user", "user", targetUid, "Deleted user profile $targetUid")
    }
}
