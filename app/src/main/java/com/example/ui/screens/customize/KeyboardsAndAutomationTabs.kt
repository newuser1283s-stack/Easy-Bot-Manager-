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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import com.example.data.model.BotKeyboard
import com.example.data.model.BotRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.viewmodel.MainViewModel
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun KeyboardsTab(vm: MainViewModel, bot: BotRecord) {
  val keyboards by vm.selectedBotKeyboards.collectAsStateWithLifecycle()
  var showBuilder by remember { mutableStateOf(false) }
  var testTargetKb by remember { mutableStateOf<BotKeyboard?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Button(onClick = { showBuilder = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("New Inline Keyboard")
      }
    }

    if (keyboards.isEmpty()) {
      item {
        EmptyStateView(
          icon = Icons.Rounded.GridView,
          title = "No inline keyboards yet",
          subtitle = "Build Telegram inline button rows triggered by commands like /menu.",
        )
      }
    } else {
      items(keyboards, key = { it.id }) { kb ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(kb.name, style = MaterialTheme.typography.titleMedium)
                Text("Trigger: ${kb.triggerCommand}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              }
              IconButton(onClick = { testTargetKb = kb }) {
                Icon(Icons.Rounded.Send, contentDescription = "Send test keyboard")
              }
              IconButton(onClick = { vm.deleteSubDoc(bot.id, "keyboards", kb.id, kb.name) }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete keyboard", tint = MaterialTheme.colorScheme.error)
              }
            }
            Text(kb.messageText, style = MaterialTheme.typography.bodyMedium)
            // Live Telegram Inline Keyboard preview
            val rows = remember(kb.rowsJson) {
              try {
                val arr = JSONArray(kb.rowsJson)
                List(arr.length()) { r ->
                  val row = arr.getJSONArray(r)
                  List(row.length()) { c -> row.getJSONObject(c).optString("text", "Button") }
                }
              } catch (_: Exception) {
                emptyList()
              }
            }
            rows.forEach { row ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { btnLabel ->
                  Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Text(
                      text = btnLabel,
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showBuilder) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("/menu") }
    var message by remember { mutableStateOf("Choose an option below:") }
    var btn1Text by remember { mutableStateOf("Website") }
    var btn1Payload by remember { mutableStateOf("https://telegram.org") }
    var btn2Text by remember { mutableStateOf("Support") }
    var btn2Payload by remember { mutableStateOf("action:support") }

    AlertDialog(
      onDismissRequest = { showBuilder = false },
      title = { Text("Inline Keyboard Builder") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Template Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Trigger Command") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message Text") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = btn1Text, onValueChange = { btn1Text = it }, label = { Text("Button 1 Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = btn1Payload, onValueChange = { btn1Payload = it }, label = { Text("Button 1 URL or callback_data") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = btn2Text, onValueChange = { btn2Text = it }, label = { Text("Button 2 Label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = btn2Payload, onValueChange = { btn2Payload = it }, label = { Text("Button 2 URL or callback_data") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(onClick = {
          val row = JSONArray()
          if (btn1Text.isNotBlank()) {
            val b = JSONObject().put("text", btn1Text.trim())
            if (btn1Payload.startsWith("http")) b.put("url", btn1Payload.trim()) else b.put("callback_data", btn1Payload.ifBlank { "btn_1" })
            row.put(b)
          }
          if (btn2Text.isNotBlank()) {
            val b = JSONObject().put("text", btn2Text.trim())
            if (btn2Payload.startsWith("http")) b.put("url", btn2Payload.trim()) else b.put("callback_data", btn2Payload.ifBlank { "btn_2" })
            row.put(b)
          }
          val markup = JSONArray().put(row).toString()
          vm.saveKeyboard(bot, name.ifBlank { "Menu" }, trigger, message, markup)
          showBuilder = false
        }) { Text("Save Keyboard") }
      },
      dismissButton = { TextButton(onClick = { showBuilder = false }) { Text("Cancel") } },
    )
  }

  testTargetKb?.let { kb ->
    var chatIdText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { testTargetKb = null },
      title = { Text("Send Test Keyboard") },
      text = {
        OutlinedTextField(
          value = chatIdText,
          onValueChange = { chatIdText = it },
          label = { Text("Recipient Telegram Chat ID") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          val cid = chatIdText.trim().toLongOrNull()
          if (cid != null) vm.sendKeyboardTest(bot, cid, kb)
          else vm.toast("Enter a valid numeric Chat ID.")
          testTargetKb = null
        }) { Text("Send") }
      },
      dismissButton = { TextButton(onClick = { testTargetKb = null }) { Text("Cancel") } },
    )
  }
}

@Composable
fun AutomationTab(vm: MainViewModel, bot: BotRecord) {
  val automations by vm.selectedBotAutomations.collectAsStateWithLifecycle()
  var showAdd by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Core toggles: User Registration & Referral System
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Core Automation", style = MaterialTheme.typography.titleMedium)
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Auto User Registration", style = MaterialTheme.typography.bodyLarge)
              Text("Saves Telegram senders to this bot's isolated database.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = bot.userRegistrationEnabled,
              onCheckedChange = { vm.updateBotSettings(bot, mapOf("userRegistrationEnabled" to it), "User registration updated.") },
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Referral Tracking", style = MaterialTheme.typography.bodyLarge)
              Text("Captures /start REF123 codes for each user.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = bot.referralEnabled,
              onCheckedChange = { vm.updateBotSettings(bot, mapOf("referralEnabled" to it), "Referral system updated.") },
            )
          }
        }
      }
    }

    item {
      OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add Automation Rule")
      }
    }

    if (automations.isEmpty()) {
      item {
        EmptyStateView(
          icon = Icons.Rounded.AutoAwesome,
          title = "No automation rules yet",
          subtitle = "Configure auto-replies, scheduled messages, referral bonuses, or notification triggers.",
        )
      }
    } else {
      items(automations, key = { it.id }) { rule ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(rule.title, style = MaterialTheme.typography.titleMedium)
              Text(
                text = "${rule.kind.uppercase()}${rule.triggerText?.let { " • Trigger: \"$it\"" }.orEmpty()}${rule.scheduleTime?.let { " • $it" }.orEmpty()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(rule.payloadText, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            Switch(checked = rule.enabled, onCheckedChange = { vm.toggleAutomation(bot, rule.id, it) })
            IconButton(onClick = { vm.deleteSubDoc(bot.id, "automations", rule.id, rule.title) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  if (showAdd) {
    var kind by remember { mutableStateOf("auto_reply") }
    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAdd = false },
      title = { Text("New Automation Rule") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = kind == "auto_reply", onClick = { kind = "auto_reply" }, label = { Text("Auto Reply") })
            FilterChip(selected = kind == "scheduled", onClick = { kind = "scheduled" }, label = { Text("Scheduled") })
            FilterChip(selected = kind == "referral", onClick = { kind = "referral" }, label = { Text("Referral") })
          }
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Rule Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          if (kind == "auto_reply") {
            OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Keyword Trigger") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
          if (kind == "scheduled") {
            OutlinedTextField(value = schedule, onValueChange = { schedule = it }, label = { Text("Schedule (e.g. Daily 09:00 UTC)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
          OutlinedTextField(value = payload, onValueChange = { payload = it }, label = { Text("Message / Action Payload") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(onClick = {
          if (title.isNotBlank() && payload.isNotBlank()) {
            vm.saveAutomation(bot, kind, title, trigger.takeIf { it.isNotBlank() }, payload, schedule.takeIf { it.isNotBlank() })
          }
          showAdd = false
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
    )
  }
}
