package com.example.ui.screens.customize

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BotCommand
import com.example.data.model.BotRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.viewmodel.MainViewModel

@Composable
fun CommandsTab(vm: MainViewModel, bot: BotRecord) {
  val commands by vm.selectedBotCommands.collectAsStateWithLifecycle()
  var showAdd by remember { mutableStateOf(false) }
  var editing by remember { mutableStateOf<BotCommand?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { editing = null; showAdd = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Add Command")
        }
        OutlinedButton(onClick = { vm.syncCommandsToTelegram(bot, commands) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
          Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Sync Menu")
        }
      }
    }

    if (commands.isEmpty()) {
      item {
        EmptyStateView(
          icon = Icons.Rounded.Tune,
          title = "No custom commands yet",
          subtitle = "Create slash commands like /start, /help, or /price and sync them to Telegram's menu.",
        )
      }
    } else {
      items(commands, key = { it.id }) { cmd ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(cmd.command, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
              Text(cmd.description.ifBlank { "No description" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(cmd.responseText, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            }
            Switch(
              checked = cmd.enabled,
              onCheckedChange = { vm.saveCommand(bot, cmd.id, cmd.command, cmd.description, cmd.responseText, it) },
            )
            IconButton(onClick = { vm.deleteSubDoc(bot.id, "commands", cmd.id, cmd.command) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete command", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  if (showAdd) {
    var cmd by remember { mutableStateOf(editing?.command ?: "/") }
    var desc by remember { mutableStateOf(editing?.description ?: "") }
    var resp by remember { mutableStateOf(editing?.responseText ?: "") }
    AlertDialog(
      onDismissRequest = { showAdd = false },
      title = { Text(if (editing == null) "New Command" else "Edit Command") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(value = cmd, onValueChange = { cmd = it }, label = { Text("Command (e.g. /start)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Menu Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = resp, onValueChange = { resp = it }, label = { Text("Fallback Reply Message") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(onClick = {
          if (cmd.isNotBlank()) vm.saveCommand(bot, editing?.id, cmd, desc, resp, true)
          showAdd = false
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
    )
  }
}

@Composable
fun MessagesTab(vm: MainViewModel, bot: BotRecord) {
  val botUsers by vm.selectedBotUsers.collectAsStateWithLifecycle()
  var welcome by remember(bot.id) { mutableStateOf(bot.welcomeMessage.orEmpty()) }
  var help by remember(bot.id) { mutableStateOf(bot.helpMessage.orEmpty()) }
  var fallback by remember(bot.id) { mutableStateOf(bot.fallbackMessage.orEmpty()) }
  var broadcastText by remember { mutableStateOf("") }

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
          Text("Default Bot Messages", style = MaterialTheme.typography.titleMedium)
          OutlinedTextField(value = welcome, onValueChange = { welcome = it }, label = { Text("Welcome Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = help, onValueChange = { help = it }, label = { Text("Help Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = fallback, onValueChange = { fallback = it }, label = { Text("Fallback Reply (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              vm.updateBotSettings(
                bot,
                mapOf(
                  "welcomeMessage" to welcome.take(2000),
                  "helpMessage" to help.take(2000),
                  "fallbackMessage" to fallback.take(2000),
                ),
                successMsg = "Messages updated.",
              )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Messages")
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
          Text("Broadcast to Users (${botUsers.size})", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Sends a real Telegram message via sendMessage() to every registered user stored for this bot.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = broadcastText,
            onValueChange = { broadcastText = it },
            label = { Text("Announcement Text") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
          Button(
            onClick = {
              if (broadcastText.isNotBlank()) {
                vm.broadcastMessage(bot, botUsers, broadcastText)
                broadcastText = ""
              }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = botUsers.isNotEmpty() && broadcastText.isNotBlank(),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Send Broadcast")
          }
        }
      }
    }
  }
}
