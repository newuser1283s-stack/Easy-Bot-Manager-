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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.UiState
import com.example.data.php.PhpRuntimeDocs
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusRunning
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
  vm: MainViewModel,
  firebaseUser: FirebaseUser,
  themeMode: String,
  languageCode: String,
  onSetTheme: (String) -> Unit,
  onSetLanguage: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val profileState by vm.userProfile.collectAsStateWithLifecycle()
  val profile = (profileState as? UiState.Success)?.data
  val notificationsEnabled = profile?.notificationsEnabled ?: true
  var showBackendGuide by remember { mutableStateOf(false) }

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
        Text(strings.settings, style = MaterialTheme.typography.headlineLarge)
      }

      // Profile Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (firebaseUser.photoUrl != null) {
              AsyncImage(
                model = firebaseUser.photoUrl,
                contentDescription = "Profile photo",
                modifier = Modifier.size(56.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else {
              Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(56.dp)) {
                Box(contentAlignment = Alignment.Center) {
                  Text((firebaseUser.displayName ?: "U").take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                }
              }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(profile?.displayName ?: firebaseUser.displayName ?: "Bot Builder", style = MaterialTheme.typography.titleLarge)
              Text(firebaseUser.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StatusRunning, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (vm.isAdmin) "Super Admin • Google OAuth" else "Verified Google OAuth",
                  style = MaterialTheme.typography.labelSmall,
                  color = StatusRunning,
                )
              }
            }
          }
        }
      }

      // Appearance
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(selected = themeMode == "dark", onClick = { onSetTheme("dark") }, label = { Text("Dark") })
              FilterChip(selected = themeMode == "light", onClick = { onSetTheme("light") }, label = { Text("Light") })
              FilterChip(selected = themeMode == "system", onClick = { onSetTheme("system") }, label = { Text("System") })
            }
          }
        }
      }

      // Language (English / Bengali)
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(selected = languageCode == "en", onClick = { onSetLanguage("en") }, label = { Text("English") })
              FilterChip(selected = languageCode == "bn", onClick = { onSetLanguage("bn") }, label = { Text("বাংলা (Bengali)") })
            }
          }
        }
      }

      // Notifications & Security
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
              Column(modifier = Modifier.weight(1f)) {
                Text(strings.notificationsLabel, style = MaterialTheme.typography.titleMedium)
                Text("Receive bot status & runtime alert notices.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(checked = notificationsEnabled, onCheckedChange = { vm.updateUserPreferences(notificationsEnabled = it) })
            }
            Row(verticalAlignment = Alignment.Top) {
              Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Bot tokens encrypted with Android Keystore AES-256-GCM. Strict per-user Firestore ownership rules active.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // External PHP 8.2+ Webhook Runtime Guide
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("External PHP 8.2+ Webhook Backend", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Direct Polling executes safe PHP bot scripts right on this device. For 24/7 webhooks and unrestricted server-side PHP 8.2+ with MySQL, connect an external HTTPS worker.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { showBackendGuide = true }, shape = RoundedCornerShape(12.dp)) {
              Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("View PHP 8.2+ Worker Blueprint")
            }
          }
        }
      }

      // Sign Out
      item {
        Button(
          onClick = onSignOut,
          modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_button"),
          colors = ButtonDefaults.buttonColors(containerColor = StatusError),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(strings.logout)
        }
      }
    }
  }

  if (showBackendGuide) {
    AlertDialog(
      onDismissRequest = { showBackendGuide = false },
      title = { Text("PHP 8.2+ Webhook Worker") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          Text(
            text = PhpRuntimeDocs.externalPhpBackendGuide,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
          )
        }
      },
      confirmButton = { TextButton(onClick = { showBackendGuide = false }) { Text("Close") } },
    )
  }
}
