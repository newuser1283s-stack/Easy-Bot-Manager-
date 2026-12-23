package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.AppSettings
import com.example.data.model.UiState
import com.example.ui.components.BotStatusChip
import com.example.ui.components.MetricCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.StatusStopped
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AdminPanelScreen(vm: MainViewModel) {
  val strings = LocalAppStrings.current
  if (!vm.isAdmin) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text("Unauthorized: Super Admin role required.", color = StatusError)
    }
    return
  }

  val appSettings by vm.appSettings.collectAsStateWithLifecycle()
  val usersState by vm.allUsersAdmin.collectAsStateWithLifecycle()
  val botsState by vm.allBotsAdmin.collectAsStateWithLifecycle()
  val auditState by vm.auditLogs.collectAsStateWithLifecycle()

  val users = (usersState as? UiState.Success)?.data.orEmpty()
  val bots = (botsState as? UiState.Success)?.data.orEmpty()
  val audits = (auditState as? UiState.Success)?.data.orEmpty()

  var section by remember { mutableStateOf("overview") }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .statusBarsPadding(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(strings.adminPanelTitle, style = MaterialTheme.typography.headlineMedium)
            Text("RBAC Verified Owner Console", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          }
        }
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(
            listOf(
              "overview" to "Overview",
              "users" to "Users (${users.size})",
              "bots" to "Bots (${bots.size})",
              "branding" to "Branding",
              "logs" to "System Logs",
            )
          ) { (key, label) ->
            FilterChip(selected = section == key, onClick = { section = key }, label = { Text(label) })
          }
        }
      }

      when (section) {
        "overview" -> {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard("Registered Users", users.size.toString(), Icons.Rounded.Group, StatusInfo, Modifier.weight(1f))
                MetricCard("Total Bots", bots.size.toString(), Icons.Rounded.SmartToy, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard("Running Bots", bots.count { it.status == "running" }.toString(), Icons.Rounded.PlayCircle, StatusRunning, Modifier.weight(1f))
                MetricCard("Stopped / Err", bots.count { it.status != "running" }.toString(), Icons.Rounded.StopCircle, StatusStopped, Modifier.weight(1f))
              }
            }
          }
        }

        "users" -> {
          items(users, key = { it.userId }) { u ->
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                  Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    text = u.status.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (u.status == "active") StatusRunning else StatusError,
                  )
                }
                IconButton(
                  onClick = {
                    val next = if (u.status == "active") "suspended" else "active"
                    vm.adminSetUserStatus(u.userId, next)
                  },
                ) {
                  Icon(
                    if (u.status == "active") Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                    contentDescription = if (u.status == "active") "Suspend user" else "Activate user",
                    tint = if (u.status == "active") StatusStopped else StatusRunning,
                  )
                }
                if (u.userId != vm.currentUserId) {
                  IconButton(onClick = { vm.adminDeleteUser(u.userId) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete user", tint = StatusError)
                  }
                }
              }
            }
          }
        }

        "bots" -> {
          items(bots, key = { it.id }) { b ->
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${b.name} (@${b.username})", style = MaterialTheme.typography.titleMedium)
                  Text("Owner: ${b.ownerId.take(10)}… • ${b.maskedToken}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BotStatusChip(b.status)
                IconButton(onClick = { vm.stopBot(b) }) {
                  Icon(Icons.Rounded.Stop, contentDescription = "Force stop")
                }
                IconButton(onClick = { vm.deleteBot(b) }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete bot", tint = StatusError)
                }
              }
            }
          }
        }

        "branding" -> {
          item {
            BrandingEditorCard(appSettings = appSettings, onSave = { vm.saveAppSettings(it) })
          }
        }

        "logs" -> {
          items(audits, key = { it.id }) { log ->
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                  Text("${log.actorEmail} • ${log.action} • ${formatTimestamp(log.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BrandingEditorCard(
  appSettings: AppSettings,
  onSave: (AppSettings) -> Unit,
) {
  var appName by remember { mutableStateOf(appSettings.appName) }
  var headline by remember { mutableStateOf(appSettings.welcomeHeadline) }
  var subtitle by remember { mutableStateOf(appSettings.welcomeSubtitle) }
  var announcement by remember { mutableStateOf(appSettings.announcement) }
  var accent by remember { mutableStateOf(appSettings.accentPreset) }
  var version by remember { mutableStateOf(appSettings.appVersion) }
  var maintenance by remember { mutableStateOf(appSettings.maintenanceMode) }

  LaunchedEffect(appSettings.updatedAt) {
    appName = appSettings.appName
    headline = appSettings.welcomeHeadline
    subtitle = appSettings.welcomeSubtitle
    announcement = appSettings.announcement
    accent = appSettings.accentPreset
    version = appSettings.appVersion
    maintenance = appSettings.maintenanceMode
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Live Application Branding", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
      OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("Application Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(value = headline, onValueChange = { headline = it }, label = { Text("Dashboard Headline") }, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Dashboard Subtitle") }, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Global Announcement Banner") }, minLines = 2, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("App Version") }, singleLine = true, modifier = Modifier.fillMaxWidth())

      Text("Accent Color Theme", style = MaterialTheme.typography.labelLarge)
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AccentPresets.forEach { preset ->
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(preset.primaryDark.copy(alpha = if (accent == preset.key) 1f else 0.45f))
              .clickable { accent = preset.key },
            contentAlignment = Alignment.Center,
          ) {
            if (accent == preset.key) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = preset.label, tint = MaterialTheme.colorScheme.onPrimary)
            }
          }
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Maintenance Mode", style = MaterialTheme.typography.bodyLarge)
          Text("Displays a system maintenance banner to all users.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = maintenance, onCheckedChange = { maintenance = it })
      }

      Button(
        onClick = {
          onSave(
            appSettings.copy(
              appName = appName,
              welcomeHeadline = headline,
              welcomeSubtitle = subtitle,
              announcement = announcement,
              accentPreset = accent,
              appVersion = version,
              maintenanceMode = maintenance,
            )
          )
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Publish Branding Changes")
      }
    }
  }
}
