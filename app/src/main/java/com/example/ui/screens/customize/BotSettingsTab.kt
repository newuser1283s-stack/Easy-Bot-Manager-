package com.example.ui.screens.customize

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.security.TokenCryptoManager
import com.example.data.model.BotRecord
import com.example.ui.components.ConfirmDialog
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.MainViewModel

@Composable
fun BotSettingsTab(vm: MainViewModel, bot: BotRecord) {
  var name by remember(bot.id) { mutableStateOf(bot.name) }
  var description by remember(bot.id) { mutableStateOf(bot.description.orEmpty()) }
  var mode by remember(bot.id) { mutableStateOf(bot.executionMode) }
  var webhookUrl by remember(bot.id) { mutableStateOf(bot.webhookUrl.orEmpty()) }
  var showRotate by remember { mutableStateOf(false) }
  var newToken by remember { mutableStateOf("") }
  var showDelete by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("General Configuration", style = MaterialTheme.typography.titleMedium)
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Bot Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
          )
          Text("Execution Architecture", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = mode == "polling",
              onClick = { mode = "polling" },
              label = { Text("Direct Polling") },
            )
            FilterChip(
              selected = mode == "webhook",
              onClick = { mode = "webhook" },
              label = { Text("External PHP Webhook") },
            )
          }
          if (mode == "webhook") {
            OutlinedTextField(
              value = webhookUrl,
              onValueChange = { webhookUrl = it },
              label = { Text("HTTPS Webhook URL") },
              placeholder = { Text("https://your-server.com/webhook_worker.php") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              isError = webhookUrl.isNotBlank() && !TokenCryptoManager.isValidHttpsWebhookUrl(webhookUrl),
              supportingText = {
                Text("Requires a public HTTPS endpoint hosting your isolated PHP 8.2+ runtime.")
              },
            )
          } else {
            Text(
              text = "Executes your saved PHP script, commands, inline keyboards, and auto-replies directly via api.telegram.org long-polling while active.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Button(
            onClick = {
              if (mode == "webhook" && webhookUrl.isNotBlank() && !TokenCryptoManager.isValidHttpsWebhookUrl(webhookUrl)) {
                vm.toast("Webhook URL must be a valid public HTTPS URL.")
                return@Button
              }
              vm.updateBotSettings(
                bot,
                mapOf(
                  "name" to name.trim().take(100),
                  "description" to description.trim().take(600),
                  "executionMode" to mode,
                  "webhookUrl" to webhookUrl.trim().take(500),
                ),
              )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Settings")
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Encrypted Bot Token", style = MaterialTheme.typography.titleMedium)
          }
          Text(
            text = "Stored securely via Android Keystore AES-256-GCM. Full tokens are never displayed publicly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
              text = bot.maskedToken,
              style = MaterialTheme.typography.labelLarge,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
          OutlinedButton(onClick = { showRotate = true }, shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Rotate / Re-enter Token")
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = StatusError.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Danger Zone", style = MaterialTheme.typography.titleMedium, color = StatusError)
          Button(
            onClick = { showDelete = true },
            colors = ButtonDefaults.buttonColors(containerColor = StatusError),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Delete @${bot.username}")
          }
        }
      }
    }
    item { Spacer(modifier = Modifier.height(24.dp)) }
  }

  if (showRotate) {
    AlertDialog(
      onDismissRequest = { showRotate = false },
      title = { Text("Rotate Bot Token") },
      text = {
        OutlinedTextField(
          value = newToken,
          onValueChange = { newToken = it },
          label = { Text("New Telegram Bot Token") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          if (newToken.isNotBlank()) vm.rotateToken(bot, newToken)
          newToken = ""
          showRotate = false
        }) { Text("Verify & Save") }
      },
      dismissButton = { TextButton(onClick = { showRotate = false }) { Text("Cancel") } },
    )
  }

  if (showDelete) {
    ConfirmDialog(
      title = "Delete @${bot.username}?",
      message = "All runtime links will stop and this bot will be deleted.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        showDelete = false
        vm.deleteBot(bot)
      },
      onDismiss = { showDelete = false },
    )
  }
}
