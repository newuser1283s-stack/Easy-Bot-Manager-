package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.BotRecord
import com.example.ui.components.BotStatusChip
import com.example.ui.screens.customize.AutomationTab
import com.example.ui.screens.customize.BotSettingsTab
import com.example.ui.screens.customize.CommandsTab
import com.example.ui.screens.customize.DatabaseTab
import com.example.ui.screens.customize.FileManagerTab
import com.example.ui.screens.customize.KeyboardsTab
import com.example.ui.screens.customize.LogsTab
import com.example.ui.screens.customize.MessagesTab
import com.example.ui.screens.customize.PhpEditorTab
import com.example.ui.theme.StatusRunning
import com.example.ui.viewmodel.MainViewModel

private data class CustomizeTabItem(val label: String, val icon: ImageVector)

@Composable
fun BotCustomizeScreen(
  vm: MainViewModel,
  bot: BotRecord?,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val busyIds by vm.busyBotIds.collectAsStateWithLifecycle()
  var selectedTab by remember { mutableIntStateOf(0) }

  if (bot == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
    return
  }

  val isBusy = bot.id in busyIds
  val tabs = remember(strings) {
    listOf(
      CustomizeTabItem(strings.tabPhpEditor, Icons.Rounded.Code),
      CustomizeTabItem(strings.tabBotSettings, Icons.Rounded.Settings),
      CustomizeTabItem(strings.tabCommands, Icons.Rounded.Tune),
      CustomizeTabItem(strings.tabMessages, Icons.Rounded.Message),
      CustomizeTabItem(strings.tabKeyboards, Icons.Rounded.GridView),
      CustomizeTabItem(strings.tabAutomation, Icons.Rounded.AutoAwesome),
      CustomizeTabItem(strings.tabDatabase, Icons.Rounded.Storage),
      CustomizeTabItem(strings.tabFiles, Icons.Rounded.Folder),
      CustomizeTabItem(strings.tabLogs, Icons.Rounded.Terminal),
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .navigationBarsPadding(),
  ) {
    Surface(color = MaterialTheme.colorScheme.surface) {
      Column(modifier = Modifier.statusBarsPadding()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("customize_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = bot.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              BotStatusChip(bot.status)
            }
            Text(
              text = "@${bot.username}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (isBusy) {
            CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
          } else {
            IconButton(
              onClick = { if (bot.status == "running") vm.stopBot(bot) else vm.startBot(bot) },
              modifier = Modifier.testTag("customize_toggle_run"),
            ) {
              Icon(
                if (bot.status == "running") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (bot.status == "running") strings.stop else strings.start,
                tint = if (bot.status == "running") MaterialTheme.colorScheme.error else StatusRunning,
              )
            }
            IconButton(
              onClick = { vm.restartBot(bot) },
              modifier = Modifier.testTag("customize_restart"),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = strings.restart)
            }
          }
        }

        ScrollableTabRow(
          selectedTabIndex = selectedTab,
          edgePadding = 12.dp,
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          tabs.forEachIndexed { idx, tab ->
            Tab(
              selected = selectedTab == idx,
              onClick = { selectedTab = idx },
              modifier = Modifier.testTag("customize_tab_$idx"),
              text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(tab.label, maxLines = 1)
                }
              },
            )
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (selectedTab) {
        0 -> PhpEditorTab(vm, bot)
        1 -> BotSettingsTab(vm, bot)
        2 -> CommandsTab(vm, bot)
        3 -> MessagesTab(vm, bot)
        4 -> KeyboardsTab(vm, bot)
        5 -> AutomationTab(vm, bot)
        6 -> DatabaseTab(vm, bot)
        7 -> FileManagerTab(vm, bot)
        8 -> LogsTab(vm, bot)
      }
    }
  }
}
