package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.security.TokenCryptoManager
import com.example.core.security.friendlyFirestoreMessage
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
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.php.PhpBotEngine
import com.example.data.php.PhpValidationResult
import com.example.data.repository.BotRepository
import com.example.data.repository.BotRuntimeManager
import com.example.data.telegram.TelegramApiClient
import com.example.data.telegram.TelegramBotInfo
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppScreen {
  data object Dashboard : AppScreen
  data object MyBots : AppScreen
  data class CustomizeBot(val botId: String) : AppScreen
  data object Admin : AppScreen
  data object Settings : AppScreen
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
  val repository: BotRepository,
  val currentUserId: String,
  private val firebaseUser: FirebaseUser,
) : ViewModel() {

  val runtimeManager = BotRuntimeManager(repository)
  val isAdmin: Boolean = repository.isCurrentUserAdmin()

  private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Dashboard)
  val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

  private val _showNewBotSheet = MutableStateFlow(false)
  val showNewBotSheet: StateFlow<Boolean> = _showNewBotSheet.asStateFlow()

  private val _busyBotIds = MutableStateFlow<Set<String>>(emptySet())
  val busyBotIds: StateFlow<Set<String>> = _busyBotIds.asStateFlow()

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  private val _selectedBotId = MutableStateFlow<String?>(null)

  init {
    viewModelScope.launch {
      repository.ensureUserProfile(firebaseUser)
    }
  }

  private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val fsErr = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val root = fsErr ?: error
        Log.w(TAG, "Stream error ($label)", root)
        emit(UiState.Error(friendlyFirestoreMessage(root, "Failed to load $label")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val userProfile: StateFlow<UiState<UserProfile?>> =
    repository.observeCurrentUserProfile(currentUserId).toUiState("profile")

  val appSettings: StateFlow<AppSettings> =
    repository.observeAppSettings(currentUserId)
      .catch { e ->
        val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsErr == null && e is CancellationException) throw e
        emit(AppSettings())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())

  val myBots: StateFlow<UiState<List<BotRecord>>> =
    repository.observeMyBots(currentUserId).toUiState("bots")

  val auditLogs: StateFlow<UiState<List<AuditLog>>> =
    repository.observeMyAuditLogs(currentUserId).toUiState("activity")

  // Admin-only streams
  val allUsersAdmin: StateFlow<UiState<List<UserProfile>>> =
    if (isAdmin) repository.observeAllUsersAdmin(currentUserId).toUiState("users")
    else MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()

  val allBotsAdmin: StateFlow<UiState<List<BotRecord>>> =
    if (isAdmin) repository.observeAllBotsAdmin(currentUserId).toUiState("all bots")
    else MutableStateFlow<UiState<List<BotRecord>>>(UiState.Success(emptyList())).asStateFlow()

  // Selected Bot Subcollection Streams
  val selectedBotCode: StateFlow<BotCode?> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(null) else repository.observeBotCode(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(null)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val selectedBotBackups: StateFlow<List<BotBackup>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeBotBackups(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotCommands: StateFlow<List<BotCommand>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeCommands(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotKeyboards: StateFlow<List<BotKeyboard>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeKeyboards(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotAutomations: StateFlow<List<BotAutomation>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeAutomations(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotFiles: StateFlow<List<BotFile>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeFiles(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotUsers: StateFlow<List<BotUserRecord>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeBotUsers(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotTables: StateFlow<List<BotDbTable>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeDbTables(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotRecords: StateFlow<List<BotDbRecord>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeDbRecords(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val selectedBotLogs: StateFlow<List<BotLog>> = _selectedBotId.flatMapLatest { id ->
    if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeBotLogs(id, currentUserId)
  }.catch { e ->
    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (fsErr == null && e is CancellationException) throw e
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  fun navigate(screen: AppScreen) {
    if (screen is AppScreen.Admin && !isAdmin) {
      toast("Super Admin access required.")
      return
    }
    _currentScreen.value = screen
    if (screen is AppScreen.CustomizeBot) {
      _selectedBotId.value = screen.botId
    }
  }

  fun setShowNewBotSheet(show: Boolean) {
    _showNewBotSheet.value = show
  }

  fun toast(message: String) {
    _toastMessages.tryEmit(message)
  }

  // --- Telegram Bot Verification & CRUD ---
  suspend fun verifyTelegramToken(rawToken: String): Result<TelegramBotInfo> {
    val res = TelegramApiClient.getMe(rawToken)
    return if (res.ok && res.data != null) {
      Result.success(res.data)
    } else {
      Result.failure(IllegalStateException(res.errorDescription ?: "Invalid Telegram bot token."))
    }
  }

  fun createBot(
    name: String,
    username: String,
    description: String,
    rawToken: String,
    telegramBotId: Long?,
    onDone: (Boolean) -> Unit,
  ) {
    viewModelScope.launch {
      val res = repository.createBot(name, username, description, rawToken, telegramBotId)
      res.onSuccess {
        toast("Bot @$username created and token encrypted.")
        _showNewBotSheet.value = false
        onDone(true)
      }.onFailure { err ->
        toast(friendlyFirestoreMessage(err, "Failed to save bot"))
        onDone(false)
      }
    }
  }

  fun startBot(bot: BotRecord) {
    if (bot.id in _busyBotIds.value) return
    viewModelScope.launch {
      _busyBotIds.value = _busyBotIds.value + bot.id
      val res = runtimeManager.startBot(bot)
      _busyBotIds.value = _busyBotIds.value - bot.id
      res.onSuccess { toast(it) }.onFailure { toast(it.message ?: "Failed to start bot") }
    }
  }

  fun stopBot(bot: BotRecord) {
    if (bot.id in _busyBotIds.value) return
    viewModelScope.launch {
      _busyBotIds.value = _busyBotIds.value + bot.id
      val res = runtimeManager.stopBot(bot)
      _busyBotIds.value = _busyBotIds.value - bot.id
      res.onSuccess { toast(it) }.onFailure { toast(it.message ?: "Failed to stop bot") }
    }
  }

  fun restartBot(bot: BotRecord) {
    if (bot.id in _busyBotIds.value) return
    viewModelScope.launch {
      _busyBotIds.value = _busyBotIds.value + bot.id
      val res = runtimeManager.restartBot(bot)
      _busyBotIds.value = _busyBotIds.value - bot.id
      res.onSuccess { toast(it) }.onFailure { toast(it.message ?: "Failed to restart bot") }
    }
  }

  fun deleteBot(bot: BotRecord) {
    viewModelScope.launch {
      runtimeManager.stopBot(bot)
      repository.deleteBot(bot.id, bot.username)
        .onSuccess {
          toast("Deleted @${bot.username}")
          if (_currentScreen.value is AppScreen.CustomizeBot &&
            (_currentScreen.value as AppScreen.CustomizeBot).botId == bot.id
          ) {
            navigate(AppScreen.MyBots)
          }
        }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to delete bot")) }
    }
  }

  fun updateBotSettings(bot: BotRecord, updates: Map<String, Any?>, successMsg: String = "Bot settings saved.") {
    viewModelScope.launch {
      repository.updateBotFields(bot.id, updates)
        .onSuccess {
          repository.appendBotLog(bot.id, bot.ownerId, "info", "settings", successMsg)
          toast(successMsg)
        }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to save settings")) }
    }
  }

  fun rotateToken(bot: BotRecord, newRawToken: String) {
    viewModelScope.launch {
      val verified = verifyTelegramToken(newRawToken)
      verified.onSuccess { info ->
        repository.rotateBotToken(bot.id, newRawToken, info.id, info.username)
          .onSuccess {
            repository.appendBotLog(bot.id, bot.ownerId, "ok", "security", "Rotated encrypted token for @${info.username}")
            toast("Token verified & rotated for @${info.username}")
          }
          .onFailure { toast(friendlyFirestoreMessage(it, "Failed to save rotated token")) }
      }.onFailure { err ->
        toast(err.message ?: "Invalid bot token")
      }
    }
  }

  // --- PHP Code Editor ---
  fun validatePhp(code: String): PhpValidationResult = PhpBotEngine.validate(code)

  fun savePhpCode(bot: BotRecord, existing: BotCode?, fileName: String, content: String, backupNote: String?) {
    val validation = PhpBotEngine.validate(content)
    val status = if (validation.isValid) "valid" else "error"
    viewModelScope.launch {
      repository.saveBotCode(
        botId = bot.id,
        ownerUid = bot.ownerId,
        existingDocId = existing?.id,
        fileName = fileName,
        content = content,
        syntaxStatus = status,
        syntaxMessage = validation.summary,
        currentVersion = existing?.version ?: 0L,
        createBackupNote = backupNote,
      ).onSuccess {
        toast(if (validation.isValid) "PHP code saved & validated." else "Code saved with syntax warnings.")
      }.onFailure {
        toast(friendlyFirestoreMessage(it, "Failed to save PHP code"))
      }
    }
  }

  // --- Commands & Telegram Sync ---
  fun saveCommand(bot: BotRecord, cmdId: String?, command: String, description: String, responseText: String, enabled: Boolean) {
    viewModelScope.launch {
      repository.saveCommand(bot.id, bot.ownerId, cmdId, command, description, responseText, enabled)
        .onSuccess { toast("Command saved.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to save command")) }
    }
  }

  fun deleteSubDoc(botId: String, subcollection: String, docId: String, label: String) {
    viewModelScope.launch {
      repository.deleteSubDoc(botId, subcollection, docId)
        .onSuccess { toast("$label deleted.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Delete failed")) }
    }
  }

  fun syncCommandsToTelegram(bot: BotRecord, commands: List<BotCommand>) {
    viewModelScope.launch {
      val token = TokenCryptoManager.decrypt(bot.encryptedToken, bot.tokenIv)
      if (token == null) {
        toast("Rotate bot token on this device to sync commands.")
        return@launch
      }
      val pairs = commands.filter { it.enabled }.map { it.command to it.description }
      val res = TelegramApiClient.setMyCommands(token, pairs)
      if (res.ok) {
        repository.appendBotLog(bot.id, bot.ownerId, "ok", "telegram", "Synced ${pairs.size} commands via setMyCommands.")
        toast("Synced ${pairs.size} commands to Telegram menu!")
      } else {
        repository.appendBotLog(bot.id, bot.ownerId, "error", "telegram", "setMyCommands failed: ${res.errorDescription}")
        toast(res.errorDescription ?: "Sync failed")
      }
    }
  }

  // --- Broadcast & Test Message ---
  fun broadcastMessage(bot: BotRecord, users: List<BotUserRecord>, text: String) {
    if (users.isEmpty()) {
      toast("No registered bot users yet.")
      return
    }
    viewModelScope.launch {
      val token = TokenCryptoManager.decrypt(bot.encryptedToken, bot.tokenIv)
      if (token == null) {
        toast("Token unavailable on this device keystore.")
        return@launch
      }
      var sent = 0
      var failed = 0
      users.forEach { u ->
        val res = TelegramApiClient.sendMessage(token, u.telegramUserId, text)
        if (res.ok) sent++ else failed++
      }
      repository.appendBotLog(bot.id, bot.ownerId, "ok", "broadcast", "Broadcast sent: $sent delivered, $failed failed.")
      toast("Broadcast complete: $sent sent, $failed failed.")
    }
  }

  fun sendKeyboardTest(bot: BotRecord, chatId: Long, kb: BotKeyboard) {
    viewModelScope.launch {
      val token = TokenCryptoManager.decrypt(bot.encryptedToken, bot.tokenIv) ?: run {
        toast("Token unavailable on this device keystore."); return@launch
      }
      val res = TelegramApiClient.sendMessage(token, chatId, kb.messageText.ifBlank { kb.name }, kb.rowsJson)
      if (res.ok) {
        repository.appendBotLog(bot.id, bot.ownerId, "ok", "keyboard", "Sent keyboard '${kb.name}' to $chatId")
        toast("Inline keyboard sent to $chatId!")
      } else {
        toast(res.errorDescription ?: "Failed to send keyboard")
      }
    }
  }

  fun saveKeyboard(bot: BotRecord, name: String, trigger: String, message: String, rowsJson: String) {
    viewModelScope.launch {
      repository.saveKeyboard(bot.id, bot.ownerId, name, trigger, message, rowsJson)
        .onSuccess { toast("Inline keyboard saved.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to save keyboard")) }
    }
  }

  fun saveAutomation(bot: BotRecord, kind: String, title: String, trigger: String?, payload: String, schedule: String?) {
    viewModelScope.launch {
      repository.saveAutomation(bot.id, bot.ownerId, kind, title, trigger, payload, schedule)
        .onSuccess { toast("Automation saved.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to save automation")) }
    }
  }

  fun toggleAutomation(bot: BotRecord, autoId: String, enabled: Boolean) {
    viewModelScope.launch {
      repository.toggleAutomation(bot.id, autoId, enabled)
        .onFailure { toast(friendlyFirestoreMessage(it, "Update failed")) }
    }
  }

  fun saveBotFile(bot: BotRecord, existingId: String?, path: String, entryType: String, mimeType: String, content: String) {
    viewModelScope.launch {
      repository.saveBotFile(bot.id, bot.ownerId, existingId, path, entryType, mimeType, content)
        .onSuccess { toast("Saved $path") }
        .onFailure { toast(it.message ?: "Failed to save file") }
    }
  }

  fun createDbTable(bot: BotRecord, tableName: String, columns: List<String>) {
    viewModelScope.launch {
      repository.createDbTable(bot.id, bot.ownerId, tableName, columns)
        .onSuccess { toast("Table '$tableName' created.") }
        .onFailure { toast(it.message ?: "Failed to create table") }
    }
  }

  fun saveDbRecord(bot: BotRecord, recordId: String?, tableId: String, tableName: String, fields: Map<String, String>) {
    viewModelScope.launch {
      repository.saveDbRecord(bot.id, bot.ownerId, recordId, tableId, tableName, fields)
        .onSuccess { toast("Record saved.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to save record")) }
    }
  }

  fun clearLogs(bot: BotRecord) {
    viewModelScope.launch {
      repository.clearBotLogs(bot.id, bot.ownerId)
        .onSuccess { toast("Logs cleared.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Failed to clear logs")) }
    }
  }

  // --- Preferences & Admin ---
  fun updateUserPreferences(
    displayName: String? = null,
    preferredLanguage: String? = null,
    themeMode: String? = null,
    notificationsEnabled: Boolean? = null,
  ) {
    viewModelScope.launch {
      repository.updateUserPreferences(currentUserId, displayName, preferredLanguage, themeMode, notificationsEnabled)
        .onFailure { toast(friendlyFirestoreMessage(it, "Could not sync preference")) }
    }
  }

  fun saveAppSettings(settings: AppSettings) {
    viewModelScope.launch {
      repository.saveAppSettings(settings)
        .onSuccess { toast("Application settings updated live.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Admin save failed")) }
    }
  }

  fun adminSetUserStatus(targetUid: String, status: String) {
    viewModelScope.launch {
      repository.adminSetUserStatus(targetUid, status)
        .onSuccess { toast("User status updated to $status.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Action failed")) }
    }
  }

  fun adminDeleteUser(targetUid: String) {
    viewModelScope.launch {
      repository.adminDeleteUserDoc(targetUid)
        .onSuccess { toast("User profile deleted.") }
        .onFailure { toast(friendlyFirestoreMessage(it, "Delete failed")) }
    }
  }

  fun shutdownRuntime() {
    runtimeManager.shutdownAll()
  }

  override fun onCleared() {
    super.onCleared()
    runtimeManager.shutdownAll()
  }

  companion object {
    private const val TAG = "MainViewModel"
  }
}
