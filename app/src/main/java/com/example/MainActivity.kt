package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.prefs.UserPrefsDataStore
import com.example.data.model.UiState
import com.example.data.repository.BotRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BotCustomizeScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MyBotsScreen
import com.example.ui.screens.NewBotDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EasyBotManagerTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      EasyBotManagerRoot()
    }
  }
}

@Composable
private fun EasyBotManagerRoot() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val prefs = remember(context) { UserPrefsDataStore(context.applicationContext) }
  val storedTheme by prefs.themeMode.collectAsStateWithLifecycle(initialValue = "dark")
  val storedLang by prefs.languageCode.collectAsStateWithLifecycle(initialValue = "en")

  var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    CompositionLocalProvider(LocalAppStrings provides stringsFor(storedLang)) {
      EasyBotManagerTheme(themeMode = storedTheme, accentPreset = "cyan") {
        AuthScreen(
          themeMode = storedTheme,
          languageCode = storedLang,
          onToggleTheme = {
            scope.launch { prefs.setThemeMode(if (storedTheme == "light") "dark" else "light") }
          },
          onToggleLanguage = {
            scope.launch { prefs.setLanguageCode(if (storedLang == "bn") "en" else "bn") }
          },
          onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
      }
    }
  } else {
    key(user.uid) {
      AuthenticatedAppShell(
        firebaseUser = user,
        prefs = prefs,
        fallbackTheme = storedTheme,
        fallbackLang = storedLang,
      )
    }
  }
}

private data class NavItem(
  val screen: AppScreen,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
)

@Composable
private fun AuthenticatedAppShell(
  firebaseUser: FirebaseUser,
  prefs: UserPrefsDataStore,
  fallbackTheme: String,
  fallbackLang: String,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val vm: MainViewModel = viewModel(
    key = firebaseUser.uid,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        MainViewModel(BotRepository(db), firebaseUser.uid, firebaseUser)
      }
    },
  )

  val profileState by vm.userProfile.collectAsStateWithLifecycle()
  val profile = (profileState as? UiState.Success)?.data
  val appSettings by vm.appSettings.collectAsStateWithLifecycle()
  val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
  val showNewBot by vm.showNewBotSheet.collectAsStateWithLifecycle()
  val botsState by vm.myBots.collectAsStateWithLifecycle()
  val effectiveTheme = profile?.themeMode ?: fallbackTheme
  val effectiveLang = profile?.preferredLanguage ?: fallbackLang
  val strings = stringsFor(effectiveLang)

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(vm) {
    vm.toastMessages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  // Back navigation for secondary sub-screens
  if (currentScreen !is AppScreen.Dashboard) {
    BackHandler {
      when (currentScreen) {
        is AppScreen.CustomizeBot -> vm.navigate(AppScreen.MyBots)
        else -> vm.navigate(AppScreen.Dashboard)
      }
    }
  }

  val navItems = remember(vm.isAdmin, strings) {
    buildList {
      add(NavItem(AppScreen.Dashboard, strings.navDashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"))
      add(NavItem(AppScreen.MyBots, strings.navMyBots, Icons.Rounded.SmartToy, Icons.Outlined.SmartToy, "nav_my_bots"))
      if (vm.isAdmin) {
        add(NavItem(AppScreen.Admin, strings.navAdmin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin"))
      }
      add(NavItem(AppScreen.Settings, strings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"))
    }
  }

  val isWideScreen = LocalConfiguration.current.screenWidthDp >= 700
  val showChrome = currentScreen !is AppScreen.CustomizeBot

  CompositionLocalProvider(LocalAppStrings provides strings) {
    EasyBotManagerTheme(
      themeMode = effectiveTheme,
      accentPreset = appSettings.accentPreset,
    ) {
      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
          if (currentScreen is AppScreen.Dashboard || currentScreen is AppScreen.MyBots) {
            FloatingActionButton(
              onClick = { vm.setShowNewBotSheet(true) },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("fab_new_bot"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = strings.newBot)
            }
          }
        },
        bottomBar = {
          if (showChrome && !isWideScreen) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 2.dp,
            ) {
              navItems.forEach { item ->
                val selected = currentScreen == item.screen
                NavigationBarItem(
                  selected = selected,
                  onClick = { vm.navigate(item.screen) },
                  icon = { Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label) },
                  label = { Text(item.label, maxLines = 1) },
                  modifier = Modifier.testTag(item.tag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          if (showChrome && isWideScreen) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
              navItems.forEach { item ->
                val selected = currentScreen == item.screen
                NavigationRailItem(
                  selected = selected,
                  onClick = { vm.navigate(item.screen) },
                  icon = { Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label) },
                  label = { Text(item.label, maxLines = 1) },
                  modifier = Modifier.testTag(item.tag),
                )
              }
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            AnimatedContent(
              targetState = currentScreen,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "screen_transition",
            ) { screen ->
              when (screen) {
                AppScreen.Dashboard -> DashboardScreen(vm = vm, firebaseUser = firebaseUser)
                AppScreen.MyBots -> MyBotsScreen(vm = vm)
                is AppScreen.CustomizeBot -> {
                  val bot = (botsState as? UiState.Success)?.data?.firstOrNull { it.id == screen.botId }
                  BotCustomizeScreen(
                    vm = vm,
                    bot = bot,
                    onBack = { vm.navigate(AppScreen.MyBots) },
                  )
                }
                AppScreen.Admin -> AdminPanelScreen(vm = vm)
                AppScreen.Settings -> SettingsScreen(
                  vm = vm,
                  firebaseUser = firebaseUser,
                  themeMode = effectiveTheme,
                  languageCode = effectiveLang,
                  onSetTheme = { mode ->
                    scope.launch { prefs.setThemeMode(mode) }
                    vm.updateUserPreferences(themeMode = mode)
                  },
                  onSetLanguage = { lang ->
                    scope.launch { prefs.setLanguageCode(lang) }
                    vm.updateUserPreferences(preferredLanguage = lang)
                  },
                  onSignOut = {
                    performSignOut(
                      credentialManager = credentialManager,
                      scope = scope,
                      beforeSignOut = { vm.shutdownRuntime() },
                    )
                  },
                )
              }
            }
          }
        }
      }

      if (showNewBot) {
        NewBotDialog(
          vm = vm,
          onDismiss = { vm.setShowNewBotSheet(false) },
        )
      }
    }
  }
}
