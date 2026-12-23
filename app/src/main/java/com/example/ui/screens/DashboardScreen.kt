package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.AuditLog
import com.example.data.model.BotRecord
import com.example.data.model.UiState
import com.example.ui.components.BotStatusChip
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.StatusStopped
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.auth.FirebaseUser

@Composable
fun DashboardScreen(
  vm: MainViewModel,
  firebaseUser: FirebaseUser,
) {
  val strings = LocalAppStrings.current
  val appSettings by vm.appSettings.collectAsStateWithLifecycle()
  val botsState by vm.myBots.collectAsStateWithLifecycle()
  val profileState by vm.userProfile.collectAsStateWithLifecycle()
  val auditState by vm.auditLogs.collectAsStateWithLifecycle()
  val busyIds by vm.busyBotIds.collectAsStateWithLifecycle()

  val profile = (profileState as? UiState.Success)?.data
  val bots = (botsState as? UiState.Success)?.data.orEmpty()
  val audits = (auditState as? UiState.Success)?.data.orEmpty()

  val totalBots = bots.size
  val runningCount = bots.count { it.status == "running" }
  val stoppedCount = bots.count { it.status != "running" }
  val totalUsers = bots.sumOf { it.userCount }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .statusBarsPadding(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Top Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Image(
              painter = painterResource(id = R.drawable.img_launcher_art),
              contentDescription = "App Logo",
              modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
              contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = appSettings.appName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (vm.isAdmin) "Super Admin • v${appSettings.appVersion}" else "v${appSettings.appVersion}",
                style = MaterialTheme.typography.labelSmall,
                color = if (vm.isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(
            onClick = { vm.navigate(AppScreen.Settings) },
            modifier = Modifier.testTag("dashboard_settings_button"),
          ) {
            if (firebaseUser.photoUrl != null) {
              AsyncImage(
                model = firebaseUser.photoUrl,
                contentDescription = "Account profile",
                modifier = Modifier.size(34.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else {
              Icon(Icons.Rounded.Settings, contentDescription = strings.settings)
            }
          }
        }
      }

      // Maintenance / Suspended Banners
      if (profile?.status == "suspended") {
        item {
          StatusBanner(
            icon = Icons.Rounded.Warning,
            text = strings.suspendedBanner,
            color = StatusError,
          )
        }
      }
      if (appSettings.maintenanceMode) {
        item {
          StatusBanner(
            icon = Icons.Rounded.Warning,
            text = strings.maintenanceBanner,
            color = StatusStopped,
          )
        }
      }
      if (appSettings.announcement.isNotBlank()) {
        item {
          StatusBanner(
            icon = Icons.Rounded.Campaign,
            text = appSettings.announcement,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Hero Welcome Banner
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        ) {
          Box(modifier = Modifier.height(152.dp)) {
            Image(
              painter = painterResource(id = R.drawable.img_bots_banner),
              contentDescription = null,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    listOf(Color(0xE6090E1A), Color(0x88090E1A))
                  )
                ),
            )
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = appSettings.welcomeHeadline.ifBlank { strings.welcomeDefault },
                  style = MaterialTheme.typography.headlineMedium,
                  color = Color.White,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = appSettings.welcomeSubtitle.ifBlank { "Signed in as ${firebaseUser.displayName ?: firebaseUser.email}" },
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFCBD5E1),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                  onClick = { vm.setShowNewBotSheet(true) },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.testTag("dashboard_new_bot_button"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(strings.newBot)
                }
              }
            }
          }
        }
      }

      // 2x2 KPI Grid
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(strings.totalBots, totalBots.toString(), Icons.Rounded.SmartToy, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            MetricCard(strings.runningBots, runningCount.toString(), Icons.Rounded.PlayCircle, StatusRunning, Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(strings.stoppedBots, stoppedCount.toString(), Icons.Rounded.StopCircle, StatusStopped, Modifier.weight(1f))
            MetricCard(strings.totalBotUsers, totalUsers.toString(), Icons.Rounded.Group, StatusInfo, Modifier.weight(1f))
          }
        }
      }

      // My Bots Preview
      item {
        SectionHeader(
          title = strings.myBotsTitle,
          actionLabel = if (bots.isNotEmpty()) "View All (${bots.size})" else null,
          onAction = { vm.navigate(AppScreen.MyBots) },
        )
      }

      when (val st = botsState) {
        is UiState.Loading -> item {
          Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> item {
          StatusBanner(Icons.Rounded.Warning, st.message, StatusError)
        }
        is UiState.Success -> {
          if (st.data.isEmpty()) {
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
            items(st.data.take(4), key = { it.id }) { bot ->
              CompactBotRow(
                bot = bot,
                isLocallyPolling = vm.runtimeManager.isLocallyPolling(bot.id),
                isBusy = bot.id in busyIds,
                onCustomize = { vm.navigate(AppScreen.CustomizeBot(bot.id)) },
              )
            }
          }
        }
      }

      // Recent Activity
      item {
        SectionHeader(title = strings.recentActivity)
      }

      if (audits.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Text(
              text = "No activity recorded yet. Create or configure a bot to see live audit history.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(audits.take(6), key = { it.id }) { log ->
          ActivityRow(log)
        }
      }

      // Account Summary Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (firebaseUser.photoUrl != null) {
              AsyncImage(
                model = firebaseUser.photoUrl,
                contentDescription = "User avatar",
                modifier = Modifier.size(46.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = (firebaseUser.displayName ?: "U").take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = profile?.displayName ?: firebaseUser.displayName ?: "Bot Builder",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = firebaseUser.email ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = { vm.navigate(AppScreen.Settings) }) {
              Icon(Icons.Rounded.ChevronRight, contentDescription = strings.settings)
            }
          }
        }
      }
    }
  }
}

@Composable
fun StatusBanner(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
  color: Color,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = color.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}

@Composable
private fun CompactBotRow(
  bot: BotRecord,
  isLocallyPolling: Boolean,
  isBusy: Boolean,
  onCustomize: () -> Unit,
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onCustomize),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
          else Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = bot.name,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "@${bot.username} • ${if (bot.executionMode == "webhook") "Webhook" else if (isLocallyPolling) "Live Polling" else "Polling"}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BotStatusChip(status = bot.status)
    }
  }
}

@Composable
private fun ActivityRow(log: AuditLog) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        Icons.Rounded.History,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(log.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
          text = "${log.action} • ${formatTimestamp(log.createdAt)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
