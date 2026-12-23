package com.example.ui.screens.customize

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.TokenCryptoManager
import com.example.data.model.BotDbTable
import com.example.data.model.BotFile
import com.example.data.model.BotRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.StatusStopped
import com.example.ui.viewmodel.MainViewModel
import java.util.zip.ZipInputStream

@Composable
fun DatabaseTab(vm: MainViewModel, bot: BotRecord) {
  val botUsers by vm.selectedBotUsers.collectAsStateWithLifecycle()
  val tables by vm.selectedBotTables.collectAsStateWithLifecycle()
  val records by vm.selectedBotRecords.collectAsStateWithLifecycle()

  var activeSection by remember { mutableStateOf("users") }
  var showNewTable by remember { mutableStateOf(false) }
  var addRowTable by remember { mutableStateOf<BotDbTable?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = activeSection == "users", onClick = { activeSection = "users" }, label = { Text("Bot Users (${botUsers.size})") })
        FilterChip(selected = activeSection == "tables", onClick = { activeSection = "tables" }, label = { Text("Tables (${tables.size})") })
      }
    }

    if (activeSection == "users") {
      if (botUsers.isEmpty()) {
        item {
          EmptyStateView(
            icon = Icons.Rounded.Person,
            title = "No registered Telegram users",
            subtitle = "Users appear here automatically once they message your running bot.",
          )
        }
      } else {
        items(botUsers, key = { it.id }) { u ->
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${u.firstName} ${u.lastName.orEmpty()}".trim(), style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "ID: ${u.telegramUserId}${u.username?.let { " • @$it" }.orEmpty()} • ${u.messageCount} msgs",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(onClick = { vm.deleteSubDoc(bot.id, "bot_users", u.id, u.firstName) }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete user record", tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }
    } else {
      item {
        Button(onClick = { showNewTable = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Create Custom Table")
        }
      }
      if (tables.isEmpty()) {
        item {
          EmptyStateView(
            icon = Icons.Rounded.Storage,
            title = "No custom tables yet",
            subtitle = "Create isolated per-bot tables to store orders, balances, notes, or survey entries.",
          )
        }
      } else {
        items(tables, key = { it.id }) { table ->
          val tableRows = records.filter { it.tableId == table.id }
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(table.tableName, style = MaterialTheme.typography.titleMedium)
                  Text("Cols: ${table.columns.joinToString(", ")} • ${tableRows.size} rows", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { addRowTable = table }, shape = RoundedCornerShape(10.dp)) { Text("+ Row") }
              }
              tableRows.forEach { row ->
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                  Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = row.fields.entries.joinToString(" • ") { "${it.key}: ${it.value}" },
                      style = MaterialTheme.typography.bodySmall,
                      modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { vm.deleteSubDoc(bot.id, "db_records", row.id, "Record") }) {
                      Icon(Icons.Rounded.Delete, contentDescription = "Delete row", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showNewTable) {
    var tableName by remember { mutableStateOf("") }
    var colsText by remember { mutableStateOf("key,value,note") }
    AlertDialog(
      onDismissRequest = { showNewTable = false },
      title = { Text("Create Table") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = tableName, onValueChange = { tableName = it }, label = { Text("Table Name (e.g. orders)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = colsText, onValueChange = { colsText = it }, label = { Text("Columns (comma-separated)") }, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(onClick = {
          vm.createDbTable(bot, tableName, colsText.split(","))
          showNewTable = false
        }) { Text("Create") }
      },
      dismissButton = { TextButton(onClick = { showNewTable = false }) { Text("Cancel") } },
    )
  }

  addRowTable?.let { table ->
    var fieldValues by remember(table.id) { mutableStateOf(table.columns.associateWith { "" }) }
    AlertDialog(
      onDismissRequest = { addRowTable = null },
      title = { Text("Add Row to ${table.tableName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          table.columns.forEach { col ->
            OutlinedTextField(
              value = fieldValues[col] ?: "",
              onValueChange = { v -> fieldValues = fieldValues + (col to v) },
              label = { Text(col) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          vm.saveDbRecord(bot, null, table.id, table.tableName, fieldValues)
          addRowTable = null
        }) { Text("Save Row") }
      },
      dismissButton = { TextButton(onClick = { addRowTable = null }) { Text("Cancel") } },
    )
  }
}

@Composable
fun FileManagerTab(vm: MainViewModel, bot: BotRecord) {
  val context = LocalContext.current
  val files by vm.selectedBotFiles.collectAsStateWithLifecycle()
  var showNewFile by remember { mutableStateOf(false) }
  var newEntryType by remember { mutableStateOf("file") }
  var editingFile by remember { mutableStateOf<BotFile?>(null) }

  // Safe Android Document Picker (zero storage permission required!)
  val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    try {
      val mime = context.contentResolver.getType(uri) ?: "text/plain"
      val fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "uploaded.txt"
      if (mime.contains("zip") || fileName.endsWith(".zip", ignoreCase = true)) {
        var count = 0
        context.contentResolver.openInputStream(uri)?.use { stream ->
          ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null && count < 20) {
              if (!entry.isDirectory) {
                val safeName = TokenCryptoManager.sanitizeRelativePath(entry.name)
                if (safeName != null && (safeName.endsWith(".php") || safeName.endsWith(".json") || safeName.endsWith(".txt") || safeName.endsWith(".md"))) {
                  val bytes = zis.readBytes().take(100_000).toByteArray()
                  vm.saveBotFile(bot, null, safeName, "file", "text/plain", String(bytes, Charsets.UTF_8))
                  count++
                }
              }
              zis.closeEntry()
              entry = zis.nextEntry
            }
          }
        }
        vm.toast("Safely extracted $count text/PHP files from ZIP (path-traversal protected).")
      } else {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
        vm.saveBotFile(bot, null, fileName, "file", mime, text.take(150_000))
      }
    } catch (e: Exception) {
      vm.toast("Upload failed: ${e.localizedMessage ?: "Unsupported file"}")
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { newEntryType = "file"; showNewFile = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("File")
        }
        OutlinedButton(onClick = { newEntryType = "folder"; showNewFile = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
          Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Folder")
        }
        OutlinedButton(
          onClick = { uploadLauncher.launch(arrayOf("text/*", "application/json", "application/zip", "*/*")) },
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.UploadFile, contentDescription = "Upload or extract ZIP", modifier = Modifier.size(18.dp))
        }
      }
    }

    if (files.isEmpty()) {
      item {
        EmptyStateView(
          icon = Icons.Rounded.Folder,
          title = "Bot workspace is empty",
          subtitle = "Create PHP files, organize folders, or upload ZIP archives safely with path-traversal protection.",
        )
      }
    } else {
      items(files, key = { it.id }) { file ->
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = file.entryType == "file") { editingFile = file },
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
              if (file.entryType == "folder") Icons.Rounded.Folder else Icons.Rounded.Description,
              contentDescription = null,
              tint = if (file.entryType == "folder") StatusStopped else MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(file.path, style = MaterialTheme.typography.titleMedium)
              Text(
                if (file.entryType == "folder") "Folder" else "${file.sizeBytes} bytes • ${file.mimeType}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { vm.deleteSubDoc(bot.id, "files", file.id, file.name) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  if (showNewFile) {
    var path by remember { mutableStateOf(if (newEntryType == "folder") "handlers" else "handlers/menu.php") }
    var content by remember { mutableStateOf(if (newEntryType == "folder") "" else "<?php\n// Bot module\n?>") }
    AlertDialog(
      onDismissRequest = { showNewFile = false },
      title = { Text(if (newEntryType == "folder") "Create Folder" else "Create File") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("Relative Path") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          if (newEntryType == "file") {
            OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, minLines = 5, modifier = Modifier.fillMaxWidth())
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          vm.saveBotFile(bot, null, path, newEntryType, if (path.endsWith(".php")) "text/x-php" else "text/plain", content)
          showNewFile = false
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showNewFile = false }) { Text("Cancel") } },
    )
  }

  editingFile?.let { file ->
    var content by remember(file.id) { mutableStateOf(file.content) }
    AlertDialog(
      onDismissRequest = { editingFile = null },
      title = { Text(file.path) },
      text = {
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          minLines = 8,
          maxLines = 14,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          vm.saveBotFile(bot, file.id, file.path, "file", file.mimeType, content)
          editingFile = null
        }) { Text("Save Changes") }
      },
      dismissButton = { TextButton(onClick = { editingFile = null }) { Text("Close") } },
    )
  }
}

@Composable
fun LogsTab(vm: MainViewModel, bot: BotRecord) {
  val logs by vm.selectedBotLogs.collectAsStateWithLifecycle()
  var levelFilter by remember { mutableStateOf("all") }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("all", "ok", "info", "warn", "error").forEach { lvl ->
          FilterChip(selected = levelFilter == lvl, onClick = { levelFilter = lvl }, label = { Text(lvl.uppercase()) })
        }
      }
      IconButton(onClick = { vm.clearLogs(bot) }) {
        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear logs")
      }
    }

    val filtered = logs.filter { levelFilter == "all" || it.level == levelFilter }
    if (filtered.isEmpty()) {
      EmptyStateView(
        icon = Icons.Rounded.Terminal,
        title = "No execution logs",
        subtitle = "Start the bot, save PHP code, or sync commands to see real-time runtime telemetry.",
      )
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filtered, key = { it.id }) { log ->
          val color = when (log.level) {
            "ok" -> StatusRunning
            "error" -> StatusError
            "warn" -> StatusStopped
            else -> StatusInfo
          }
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("[${log.level.uppercase()}] ${log.source}", style = MaterialTheme.typography.labelSmall, color = color)
                Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(log.message, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
            }
          }
        }
      }
    }
  }
}
