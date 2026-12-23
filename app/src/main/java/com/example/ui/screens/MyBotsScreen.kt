package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.BotRecord
import com.example.data.model.UiState
import com.example.ui.components.BotStatusChip
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatShortDate
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusRunning
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MainViewModel

@Composable
fun MyBotsScreen(vm: MainViewModel) {
  val strings = LocalAppStrings.current
  val botsState by vm.myBots.collectAsStateWithLifecycle()
  val busyIds by vm.busyBotIds.collectAsStateWithLifecycle()
  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf("all") }
  var pendingDelete by remember { mutableStateOf<BotRecord?>(null) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .statusBarsPadding(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Text(
          text = strings.myBotsTitle,
          style = MaterialTheme.typography.headlineLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      item {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          modifier = Modifier.fillMaxWidth().testTag("bots_search_input"),
          placeholder = { Text("Search bots by name or @username") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
        )
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(listOf("all" to "All", "running" to strings.running, "stopped" to strings.stopped, "error" to strings.error)) { (key, label) ->
            FilterChip(
              selected = filter == key,
              onClick = { filter = key },
              label = { Text(label) },
            )
          }
        }
      }

      when (val st = botsState) {
        is UiState.Loading -> item {
          Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> item {
          StatusBanner(Icons.Rounded.SmartToy, st.message, StatusError)
        }
        is UiState.Success -> {
          val filtered = st.data.filter { bot ->
            val matchStatus = filter == "all" || bot.status == filter
            val matchQuery = query.isBlank() ||
              bot.name.contains(query, ignoreCase = true) ||
              bot.username.contains(query, ignoreCase = true)
            matchStatus && matchQuery
          }
          if (filtered.isEmpty()) {
            item {
              EmptyStateView(
                icon = Icons.Rounded.SmartToy,
                title = strings.noBotsYet,
                subtitle = strings.noBotsHint,
                actionLabel = strings.newBot,
                onAction = { vm.setShowNewBotSheet(true) },
              )
            }
          } else {
            items(filtered, key = { it.id }) { bot ->
              BotManagementCard(
                bot = bot,
                isBusy = bot.id in busyIds,
                isLocallyPolling = vm.runtimeManager.isLocallyPolling(bot.id),
                onStart = { vm.startBot(bot) },
                onStop = { vm.stopBot(bot) },
                onRestart = { vm.restartBot(bot) },
                onCustomize = { vm.navigate(AppScreen.CustomizeBot(bot.id)) },
                onDelete = { pendingDelete = bot },
              )
            }
          }
        }
      }
    }
  }

  pendingDelete?.let { bot ->
    ConfirmDialog(
      title = "Delete @${bot.username}?",
      message = "This removes the bot record and stops its runtime. This action cannot be undone.",
      confirmLabel = strings.delete,
      isDestructive = true,
      onConfirm = {
        vm.deleteBot(bot)
        pendingDelete = null
      },
      onDismiss = { pendingDelete = null },
    )
  }
}

@Composable
private fun BotManagementCard(
  bot: BotRecord,
  isBusy: Boolean,
  isLocallyPolling: Boolean,
  onStart: () -> Unit,
  onStop: () -> Unit,
  onRestart: () -> Unit,
  onCustomize: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("bot_card_${bot.username}"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(46.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = bot.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "@${bot.username} • ${formatShortDate(bot.createdAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        BotStatusChip(status = bot.status)
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = "Token: ${bot.maskedToken}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          val modeLabel = when {
            bot.executionMode == "webhook" -> "HTTPS Webhook"
            isLocallyPolling -> "Active Polling"
            else -> "Direct Polling"
          }
          Text(
            text = modeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = if (isLocallyPolling) StatusRunning else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      if (!bot.lastError.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = bot.lastError,
          style = MaterialTheme.typography.bodySmall,
          color = StatusError,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Primary actions row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onCustomize,
          modifier = Modifier.weight(1f).testTag("customize_bot_${bot.username}"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.customize, maxLines = 1)
        }
        if (bot.status == "running") {
          OutlinedButton(
            onClick = onStop,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("stop_bot_${bot.username}"),
          ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.stop)
          }
        } else {
          Button(
            onClick = onStart,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StatusRunning),
            modifier = Modifier.testTag("start_bot_${bot.username}"),
          ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.start)
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Secondary icon actions (all 48.dp touch targets)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onRestart, enabled = !isBusy, modifier = Modifier.testTag("restart_bot_${bot.username}")) {
          Icon(Icons.Rounded.Refresh, contentDescription = strings.restart, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onCustomize) {
          Icon(Icons.Rounded.Settings, contentDescription = strings.settings, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_bot_${bot.username}")) {
          Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
        }
      }
    }
  }
}
