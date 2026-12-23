package com.example.ui.screens.customize

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BotRecord
import com.example.data.php.PhpBotEngine
import com.example.data.php.PhpRuntimeDocs
import com.example.data.php.PhpValidationResult
import com.example.ui.components.PhpSyntaxTransformation
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusRunning
import com.example.ui.viewmodel.MainViewModel

@Composable
fun PhpEditorTab(vm: MainViewModel, bot: BotRecord) {
  val botCode by vm.selectedBotCode.collectAsStateWithLifecycle()
  val backups by vm.selectedBotBackups.collectAsStateWithLifecycle()

  var fileName by remember(bot.id) { mutableStateOf("bot.php") }
  var codeText by remember(bot.id) { mutableStateOf(PhpBotEngine.DEFAULT_BOT_CODE) }
  var hydrated by remember(bot.id) { mutableStateOf(false) }
  var validation by remember { mutableStateOf<PhpValidationResult?>(null) }
  var showDocs by remember { mutableStateOf(false) }
  var showBackups by remember { mutableStateOf(false) }
  var showBackupDialog by remember { mutableStateOf(false) }
  var backupNote by remember { mutableStateOf("") }

  LaunchedEffect(botCode) {
    if (botCode != null && !hydrated) {
      fileName = botCode!!.fileName
      codeText = botCode!!.content
      hydrated = true
    }
  }

  val syntaxHighlight = remember { PhpSyntaxTransformation() }
  val lineCount = remember(codeText) { maxOf(1, codeText.count { it == '\n' } + 1) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Toolbar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = "$fileName  •  v${botCode?.version ?: 1}",
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = if (bot.executionMode == "webhook") "Runs on external PHP 8.2+ webhook" else "Runs live in sandboxed Direct Polling",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Row {
        IconButton(onClick = { showDocs = true }, modifier = Modifier.testTag("php_docs_button")) {
          Icon(Icons.Rounded.MenuBook, contentDescription = "SDK Docs")
        }
        IconButton(onClick = { showBackups = true }, modifier = Modifier.testTag("php_backups_button")) {
          Icon(Icons.Rounded.History, contentDescription = "Code Backups")
        }
        IconButton(onClick = { showBackupDialog = true }, modifier = Modifier.testTag("php_save_backup_button")) {
          Icon(Icons.Rounded.Backup, contentDescription = "Save with backup")
        }
      }
    }

    // Syntax validation result strip
    validation?.let { res ->
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (res.isValid) StatusRunning.copy(alpha = 0.14f) else StatusError.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, (if (res.isValid) StatusRunning else StatusError).copy(alpha = 0.45f)),
      ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
          Icon(
            if (res.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (res.isValid) StatusRunning else StatusError,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = res.summary,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    // Code Editor Box with line numbers & syntax highlighting
    Surface(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      color = Color(0xFF0A0F1D),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
      val vScroll = rememberScrollState()
      val hScroll = rememberScrollState()
      Row(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(vScroll)
          .padding(vertical = 12.dp),
      ) {
        // Line numbers gutter
        Column(
          modifier = Modifier
            .background(Color(0xFF070B16))
            .padding(horizontal = 10.dp),
          horizontalAlignment = Alignment.End,
        ) {
          Text(
            text = (1..lineCount).joinToString("\n"),
            style = TextStyle(
              fontFamily = JetBrainsMono,
              fontSize = 13.sp,
              lineHeight = 20.sp,
              color = Color(0xFF475569),
              textAlign = TextAlign.End,
            ),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        // Highlighted Editable Code Surface
        Box(
          modifier = Modifier
            .weight(1f)
            .horizontalScroll(hScroll)
            .padding(end = 16.dp),
        ) {
          BasicTextField(
            value = codeText,
            onValueChange = { codeText = it },
            textStyle = TextStyle(
              fontFamily = JetBrainsMono,
              fontSize = 13.sp,
              lineHeight = 20.sp,
              color = Color(0xFFE2E8F0),
            ),
            cursorBrush = SolidColor(Color(0xFF22D3EE)),
            visualTransformation = syntaxHighlight,
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 120.dp)
              .testTag("php_code_editor_input"),
          )
        }
      }
    }

    // Bottom Actions: Validate & Save
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = { validation = vm.validatePhp(codeText) },
        modifier = Modifier.weight(1f).testTag("php_validate_button"),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Validate PHP")
      }
      Button(
        onClick = {
          validation = vm.validatePhp(codeText)
          vm.savePhpCode(bot, botCode, fileName, codeText, backupNote = null)
        },
        modifier = Modifier.weight(1f).testTag("php_save_button"),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Save Code")
      }
    }
  }

  if (showBackupDialog) {
    AlertDialog(
      onDismissRequest = { showBackupDialog = false },
      title = { Text("Save Code & Create Backup") },
      text = {
        OutlinedTextField(
          value = backupNote,
          onValueChange = { backupNote = it },
          label = { Text("Backup note (optional)") },
          placeholder = { Text("Before updating /start menu") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          validation = vm.validatePhp(codeText)
          vm.savePhpCode(bot, botCode, fileName, codeText, backupNote = backupNote.ifBlank { "Manual snapshot" })
          backupNote = ""
          showBackupDialog = false
        }) { Text("Save Backup") }
      },
      dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Cancel") } },
    )
  }

  if (showBackups) {
    AlertDialog(
      onDismissRequest = { showBackups = false },
      title = { Text("Code Backups (${backups.size})") },
      text = {
        if (backups.isEmpty()) {
          Text("No backups yet. Tap the backup icon to create a snapshot before risky edits.")
        } else {
          LazyColumn(
            modifier = Modifier.height(280.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(backups, key = { it.id }) { bk ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${bk.fileName} (v${bk.version})", style = MaterialTheme.typography.labelLarge)
                    Text(
                      "${bk.note ?: "Snapshot"} • ${formatTimestamp(bk.createdAt)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(onClick = {
                    codeText = bk.content
                    fileName = bk.fileName
                    showBackups = false
                    vm.toast("Restored v${bk.version} into editor. Tap Save Code to apply.")
                  }) {
                    Icon(Icons.Rounded.Restore, contentDescription = "Restore backup")
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showBackups = false }) { Text("Close") } },
    )
  }

  if (showDocs) {
    AlertDialog(
      onDismissRequest = { showDocs = false },
      title = { Text("Telegram Bot PHP SDK") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          Text(
            text = PhpRuntimeDocs.sdkReference,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
          )
        }
      },
      confirmButton = { TextButton(onClick = { showDocs = false }) { Text("Got It") } },
    )
  }
}
