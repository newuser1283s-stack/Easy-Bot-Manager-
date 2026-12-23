package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.data.telegram.TelegramBotInfo
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusRunning
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun NewBotDialog(
  vm: MainViewModel,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val scope = rememberCoroutineScope()

  var name by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("") }
  var token by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var showToken by remember { mutableStateOf(false) }

  var isVerifying by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }
  var verifiedInfo by remember { mutableStateOf<TelegramBotInfo?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(strings.newBot) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Paste your Telegram BotFather token. It is verified directly against api.telegram.org and encrypted with AES-256-GCM before saving.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = token,
          onValueChange = {
            token = it
            verifiedInfo = null
            errorText = null
          },
          label = { Text("Telegram Bot Token *") },
          placeholder = { Text("123456789:ABCdef...") },
          singleLine = true,
          visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showToken = !showToken }) {
              Icon(
                if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = "Toggle token visibility",
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("new_bot_token_input"),
          shape = RoundedCornerShape(12.dp),
        )

        OutlinedButton(
          onClick = {
            if (token.isBlank()) {
              errorText = "Enter a Telegram bot token first."
              return@OutlinedButton
            }
            errorText = null
            isVerifying = true
            scope.launch {
              val res = vm.verifyTelegramToken(token)
              isVerifying = false
              res.onSuccess { info ->
                verifiedInfo = info
                if (name.isBlank()) name = info.firstName
                username = info.username
              }.onFailure { err ->
                verifiedInfo = null
                errorText = err.message ?: "Verification failed"
              }
            }
          },
          enabled = !isVerifying,
          modifier = Modifier.fillMaxWidth().testTag("verify_token_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          if (isVerifying) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Checking api.telegram.org...")
          } else {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.verifyToken)
          }
        }

        if (verifiedInfo != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusRunning.copy(alpha = 0.14f),
          ) {
            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusRunning, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Verified: ${verifiedInfo!!.firstName} (@${verifiedInfo!!.username})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        if (errorText != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusError.copy(alpha = 0.14f),
          ) {
            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = errorText!!,
                style = MaterialTheme.typography.bodySmall,
                color = StatusError,
              )
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Bot Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_bot_name_input"),
          shape = RoundedCornerShape(12.dp),
        )

        OutlinedTextField(
          value = username,
          onValueChange = { username = it },
          label = { Text("Telegram Bot Username *") },
          prefix = { Text("@") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_bot_username_input"),
          shape = RoundedCornerShape(12.dp),
        )

        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Description (optional)") },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("new_bot_desc_input"),
          shape = RoundedCornerShape(12.dp),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isBlank() || username.isBlank() || token.isBlank()) {
            errorText = "Name, username, and token are required."
            return@Button
          }
          if (verifiedInfo == null) {
            errorText = "Verify your token with Telegram API before saving."
            return@Button
          }
          if (!username.trim().trimStart('@').equals(verifiedInfo!!.username, ignoreCase = true)) {
            errorText = "Username must match verified @${verifiedInfo!!.username}."
            return@Button
          }
          isSaving = true
          vm.createBot(
            name = name,
            username = verifiedInfo!!.username,
            description = description,
            rawToken = token,
            telegramBotId = verifiedInfo!!.id,
          ) {
            isSaving = false
          }
        },
        enabled = !isSaving && !isVerifying,
        modifier = Modifier.testTag("save_new_bot_button"),
      ) {
        if (isSaving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        else Text("Save Bot")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) {
        Text(strings.cancel)
      }
    },
  )
}
