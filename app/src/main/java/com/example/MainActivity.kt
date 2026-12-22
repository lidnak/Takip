package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.InviteLinkHelper
import com.example.data.OkudumRepository
import com.example.data.local.LocalOkudumDatabase
import com.example.data.local.LocalOkudumRepository
import com.example.data.local.SecondarySurfaceTone
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePreferencesRepository
import com.example.data.local.ThemeSettings
import com.example.data.local.UiCustomization
import com.example.ui.ReadingTrackerScreen
import com.example.ui.ReadingViewModel
import com.example.ui.TrackerTab
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.theme.OkudumTheme
import com.example.widget.OkudumWidgetStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class PendingWidgetLaunch(
    val trackerId: String,
    val isGroup: Boolean,
    val openGuide: Boolean,
    val targetDateIso: String? = null,
    val token: Long = System.nanoTime()
)

data class PendingInviteRoute(
    val code: String,
    val autoJoinAfterSignIn: Boolean = false,
    val token: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val pendingInviteRouteFlow = MutableStateFlow<PendingInviteRoute?>(null)
    private val pendingWidgetLaunchFlow = MutableStateFlow<PendingWidgetLaunch?>(null)

    private val invitePrefs by lazy {
        getSharedPreferences(PREFS_INVITE_STORE, MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        restorePersistedInviteRoute()
        captureInviteLink(intent)
        captureWidgetLaunch(intent)

        setContent {
            val themePreferences = remember { ThemePreferencesRepository(applicationContext) }
            val themeSettings by themePreferences.themeSettingsFlow.collectAsStateWithLifecycle(
                initialValue = ThemeSettings()
            )
            val savedTrackerOrder by themePreferences.trackerOrderFlow.collectAsStateWithLifecycle(
                initialValue = emptyList()
            )
            val pendingInviteRoute by pendingInviteRouteFlow.collectAsStateWithLifecycle()
            val pendingWidgetLaunch by pendingWidgetLaunchFlow.collectAsStateWithLifecycle()
            val themeScope = rememberCoroutineScope()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeSettings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Independent live customization previews for Light and Dark modes (zero drag latency)
            var liveLightCustomization by remember { mutableStateOf(themeSettings.lightUiCustomization) }
            var liveDarkCustomization by remember { mutableStateOf(themeSettings.darkUiCustomization) }
            LaunchedEffect(themeSettings.lightUiCustomization) {
                liveLightCustomization = themeSettings.lightUiCustomization
            }
            LaunchedEffect(themeSettings.darkUiCustomization) {
                liveDarkCustomization = themeSettings.darkUiCustomization
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            val effectiveSettings = themeSettings.copy(
                lightUiCustomization = UiCustomization.DefaultLight,
                darkUiCustomization = UiCustomization.DefaultDark
            )
            val activeCustomization = effectiveSettings.customizationFor(isDark)

            OkudumTheme(
                darkTheme = isDark,
                secondaryTone = effectiveSettings.secondaryTone,
                gradientEnabled = effectiveSettings.gradientEnabled,
                uiCustomization = activeCustomization
            ) {
                OkudumAppRoot(
                    themeSettings = effectiveSettings,
                    savedTrackerOrder = savedTrackerOrder,
                    pendingInviteRoute = pendingInviteRoute,
                    onUpdatePendingInviteRoute = { updated -> persistInviteRoute(updated) },
                    onClearPendingInviteRoute = { clearPersistedInviteRoute() },
                    pendingWidgetLaunch = pendingWidgetLaunch,
                    onConsumePendingWidgetLaunch = { pendingWidgetLaunchFlow.value = null },
                    onSaveTrackerOrder = { order ->
                        themeScope.launch { themePreferences.setTrackerOrder(order) }
                    },
                    onSelectThemeMode = { mode ->
                        themeScope.launch { themePreferences.setThemeMode(mode) }
                    },
                    onSelectSecondaryTone = { tone ->
                        themeScope.launch { themePreferences.setSecondaryTone(tone) }
                    },
                    onToggleGradient = { enabled ->
                        themeScope.launch { themePreferences.setGradientEnabled(enabled) }
                    },
                    onUpdateUiCustomization = { targetDark, updated ->
                        if (targetDark) liveDarkCustomization = updated
                        else liveLightCustomization = updated
                        themeScope.launch { themePreferences.setUiCustomization(targetDark, updated) }
                    },
                    onResetModeUiCustomization = { targetDark ->
                        if (targetDark) liveDarkCustomization = UiCustomization.DefaultDark
                        else liveLightCustomization = UiCustomization.DefaultLight
                        themeScope.launch { themePreferences.resetUiCustomization(targetDark) }
                    },
                    onResetAllUiCustomizations = {
                        liveLightCustomization = UiCustomization.DefaultLight
                        liveDarkCustomization = UiCustomization.DefaultDark
                        themeScope.launch { themePreferences.resetAllUiCustomizations() }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureInviteLink(intent)
        captureWidgetLaunch(intent)
    }

    private fun restorePersistedInviteRoute() {
        val savedCode = invitePrefs.getString(KEY_PENDING_INVITE_CODE, null)
            ?.trim()
            .orEmpty()
        if (savedCode.isNotEmpty()) {
            val autoJoin = invitePrefs.getBoolean(KEY_PENDING_INVITE_AUTO_JOIN, false)
            pendingInviteRouteFlow.value = PendingInviteRoute(
                code = savedCode,
                autoJoinAfterSignIn = autoJoin
            )
        }
    }

    private fun persistInviteRoute(route: PendingInviteRoute) {
        pendingInviteRouteFlow.value = route
        invitePrefs.edit().apply {
            if (route.code.isNotBlank()) {
                putString(KEY_PENDING_INVITE_CODE, route.code)
                putBoolean(KEY_PENDING_INVITE_AUTO_JOIN, route.autoJoinAfterSignIn)
            } else {
                remove(KEY_PENDING_INVITE_CODE)
                remove(KEY_PENDING_INVITE_AUTO_JOIN)
            }
        }.apply()
    }

    private fun clearPersistedInviteRoute() {
        pendingInviteRouteFlow.value = null
        invitePrefs.edit()
            .remove(KEY_PENDING_INVITE_CODE)
            .remove(KEY_PENDING_INVITE_AUTO_JOIN)
            .apply()
    }

    private fun captureInviteLink(intent: Intent?) {
        if (intent == null) return
        val fromUri = intent.dataString
        val fromSharedText = if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else {
            null
        }
        val raw = fromUri?.takeIf { it.isNotBlank() } ?: fromSharedText ?: return
        val extracted = InviteLinkHelper.extractInviteCode(raw)
        if (!extracted.isNullOrBlank()) {
            persistInviteRoute(PendingInviteRoute(code = extracted, autoJoinAfterSignIn = false))
            intent.data = null
            intent.removeExtra(Intent.EXTRA_TEXT)
        } else if (InviteLinkHelper.isJoinRoute(raw)) {
            // Bare /join route without a valid code: still open the "Gruba Katıl" screen instead of a blank screen
            pendingInviteRouteFlow.value = PendingInviteRoute(code = "", autoJoinAfterSignIn = false)
            intent.data = null
            intent.removeExtra(Intent.EXTRA_TEXT)
        }
    }

    private fun captureWidgetLaunch(intent: Intent?) {
        val trackerId = intent?.getStringExtra(EXTRA_WIDGET_TRACKER_ID) ?: return
        if (trackerId.isBlank()) return
        val isGroup = intent.getBooleanExtra(EXTRA_WIDGET_IS_GROUP, true)
        val openGuide = intent.getBooleanExtra(EXTRA_WIDGET_OPEN_GUIDE, false)
        val targetDateIso = intent.getStringExtra(EXTRA_WIDGET_DATE_ISO)?.takeIf { it.isNotBlank() }
        pendingWidgetLaunchFlow.value = PendingWidgetLaunch(
            trackerId = trackerId,
            isGroup = isGroup,
            openGuide = openGuide,
            targetDateIso = targetDateIso
        )
        intent.removeExtra(EXTRA_WIDGET_TRACKER_ID)
        intent.removeExtra(EXTRA_WIDGET_IS_GROUP)
        intent.removeExtra(EXTRA_WIDGET_OPEN_GUIDE)
        intent.removeExtra(EXTRA_WIDGET_DATE_ISO)
    }

    companion object {
        const val EXTRA_WIDGET_TRACKER_ID = "com.example.EXTRA_WIDGET_TRACKER_ID"
        const val EXTRA_WIDGET_IS_GROUP = "com.example.EXTRA_WIDGET_IS_GROUP"
        const val EXTRA_WIDGET_OPEN_GUIDE = "com.example.EXTRA_WIDGET_OPEN_GUIDE"
        const val EXTRA_WIDGET_DATE_ISO = "com.example.EXTRA_WIDGET_DATE_ISO"
        private const val PREFS_INVITE_STORE = "okudum_invite_prefs"
        private const val KEY_PENDING_INVITE_CODE = "pending_invite_code"
        private const val KEY_PENDING_INVITE_AUTO_JOIN = "pending_invite_auto_join"
    }
}

@Composable
private fun OkudumAppRoot(
    themeSettings: ThemeSettings,
    savedTrackerOrder: List<String>,
    pendingInviteRoute: PendingInviteRoute?,
    onUpdatePendingInviteRoute: (PendingInviteRoute) -> Unit,
    onClearPendingInviteRoute: () -> Unit,
    pendingWidgetLaunch: PendingWidgetLaunch?,
    onConsumePendingWidgetLaunch: () -> Unit,
    onSaveTrackerOrder: (List<String>) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSecondaryTone: (SecondarySurfaceTone) -> Unit,
    onToggleGradient: (Boolean) -> Unit,
    onUpdateUiCustomization: (Boolean, UiCustomization) -> Unit,
    onResetModeUiCustomization: (Boolean) -> Unit,
    onResetAllUiCustomizations: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val sessionKey = user?.uid ?: "guest"
    val displayName = user?.displayName?.trim().takeUnless { it.isNullOrEmpty() }
        ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Okuyucu"

    key(sessionKey) {
        OkudumSessionHost(
            sessionKey = sessionKey,
            signedInUserId = user?.uid,
            userDisplayName = displayName,
            initialTab = TrackerTab.GROUP,
            themeSettings = themeSettings,
            savedTrackerOrder = savedTrackerOrder,
            pendingInviteRoute = pendingInviteRoute,
            onUpdatePendingInviteRoute = onUpdatePendingInviteRoute,
            onClearPendingInviteRoute = onClearPendingInviteRoute,
            pendingWidgetLaunch = pendingWidgetLaunch,
            onConsumePendingWidgetLaunch = onConsumePendingWidgetLaunch,
            onSaveTrackerOrder = onSaveTrackerOrder,
            onSelectThemeMode = onSelectThemeMode,
            onSelectSecondaryTone = onSelectSecondaryTone,
            onToggleGradient = onToggleGradient,
            onUpdateUiCustomization = onUpdateUiCustomization,
            onResetModeUiCustomization = onResetModeUiCustomization,
            onResetAllUiCustomizations = onResetAllUiCustomizations,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    }
}

@Composable
private fun OkudumSessionHost(
    sessionKey: String,
    signedInUserId: String?,
    userDisplayName: String,
    initialTab: TrackerTab,
    themeSettings: ThemeSettings,
    savedTrackerOrder: List<String>,
    pendingInviteRoute: PendingInviteRoute?,
    onUpdatePendingInviteRoute: (PendingInviteRoute) -> Unit,
    onClearPendingInviteRoute: () -> Unit,
    pendingWidgetLaunch: PendingWidgetLaunch?,
    onConsumePendingWidgetLaunch: () -> Unit,
    onSaveTrackerOrder: (List<String>) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSecondaryTone: (SecondarySurfaceTone) -> Unit,
    onToggleGradient: (Boolean) -> Unit,
    onUpdateUiCustomization: (Boolean, UiCustomization) -> Unit,
    onResetModeUiCustomization: (Boolean) -> Unit,
    onResetAllUiCustomizations: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ReadingViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val localRepository = LocalOkudumRepository(
                    LocalOkudumDatabase.getInstance(app).okudumDao()
                )
                val cloudRepository = if (!signedInUserId.isNullOrBlank()) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    OkudumRepository(FirebaseFirestore.getInstance(databaseId))
                } else {
                    null
                }
                val seedPrefs = app.getSharedPreferences("okudum_seed_prefs", android.content.Context.MODE_PRIVATE)
                val seedKey = "default_groups_seeded_v2_${signedInUserId ?: "guest"}"
                ReadingViewModel(
                    cloudRepository = cloudRepository,
                    localRepository = localRepository,
                    signedInUserId = signedInUserId,
                    userDisplayName = userDisplayName,
                    initialTab = initialTab,
                    defaultItemName = app.getString(R.string.default_tracker_item),
                    shouldSeedDefaultGroups = { !seedPrefs.getBoolean(seedKey, false) },
                    onDefaultGroupsSeeded = { seedPrefs.edit().putBoolean(seedKey, true).apply() }
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDateIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var autoOpenGuideToken by remember { mutableStateOf<Pair<String, Long>?>(null) }

    LaunchedEffect(uiState, themeSettings) {
        OkudumWidgetStore.syncFromUiState(context, uiState, themeSettings)
    }

    // Handle 1x4 / 2x4 widget taps (direct jump to tracker + optional missed date + auto-open Cevşen/Kur'an guide)
    LaunchedEffect(pendingWidgetLaunch, uiState.isLoading) {
        val launch = pendingWidgetLaunch ?: return@LaunchedEffect
        if (uiState.isLoading) return@LaunchedEffect
        onConsumePendingWidgetLaunch()
        val parsedTargetDate = launch.targetDateIso?.let { com.example.data.SimpleDate.fromIsoString(it) }
        if (launch.isGroup) {
            val matched = uiState.groupTrackers.firstOrNull {
                it.inviteCode == launch.trackerId || it.id == launch.trackerId
            }
            if (matched != null) {
                val resolvedId = matched.inviteCode.ifBlank { matched.id }
                viewModel.selectGroupTracker(resolvedId)
                if (parsedTargetDate != null) {
                    viewModel.selectGroupDate(parsedTargetDate)
                }
                if (launch.openGuide) {
                    autoOpenGuideToken = resolvedId to launch.token
                }
            }
        } else {
            val matched = uiState.personalTrackers.firstOrNull { it.id == launch.trackerId }
            if (matched != null) {
                viewModel.selectPersonalTracker(matched.id)
                if (parsedTargetDate != null) {
                    viewModel.jumpToMonth(parsedTargetDate)
                }
                if (launch.openGuide) {
                    autoOpenGuideToken = matched.id to launch.token
                }
            }
        }
    }

    // After Google Sign-In completes, automatically continue joining the persisted invite code
    LaunchedEffect(pendingInviteRoute, signedInUserId) {
        val route = pendingInviteRoute ?: return@LaunchedEffect
        if (!signedInUserId.isNullOrBlank() && route.autoJoinAfterSignIn && route.code.isNotBlank()) {
            // Reset autoJoin flag immediately so if joining fails the user sees the error on Join screen cleanly
            onUpdatePendingInviteRoute(route.copy(autoJoinAfterSignIn = false))
            viewModel.joinGroupByCode(route.code, null) {
                onClearPendingInviteRoute()
            }
        }
    }

    ReadingTrackerScreen(
        uiState = uiState,
        savedTrackerOrder = savedTrackerOrder,
        autoOpenGuideToken = autoOpenGuideToken,
        onConsumeAutoOpenGuide = { autoOpenGuideToken = null },
        isPendingInviteActive = pendingInviteRoute != null,
        pendingInviteCode = pendingInviteRoute?.code.orEmpty(),
        pendingInviteToken = pendingInviteRoute?.token ?: 0L,
        onUpdatePendingInviteCode = { nextCode ->
            val currentToken = pendingInviteRoute?.token ?: System.nanoTime()
            onUpdatePendingInviteRoute(
                PendingInviteRoute(
                    code = nextCode,
                    autoJoinAfterSignIn = false,
                    token = currentToken
                )
            )
        },
        onDismissPendingInvite = {
            viewModel.clearInviteLookup()
            onClearPendingInviteRoute()
        },
        onLookupInviteGroup = viewModel::lookupGroupPreview,
        onSignInAndJoinInvite = { code ->
            val currentToken = pendingInviteRoute?.token ?: System.nanoTime()
            onUpdatePendingInviteRoute(
                PendingInviteRoute(
                    code = code,
                    autoJoinAfterSignIn = true,
                    token = currentToken
                )
            )
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onAuthError = { message ->
                    onUpdatePendingInviteRoute(
                        PendingInviteRoute(
                            code = code,
                            autoJoinAfterSignIn = false,
                            token = currentToken
                        )
                    )
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                scope = scope
            )
        },
        onConfirmJoinInvite = { code ->
            viewModel.joinGroupByCode(code, null) {
                onClearPendingInviteRoute()
            }
        },
        onOpenExistingGroup = { groupId ->
            viewModel.clearInviteLookup()
            onClearPendingInviteRoute()
            viewModel.selectGroupTracker(groupId)
        },
        onSaveTrackerOrder = onSaveTrackerOrder,
        onOpenCreationWizard = viewModel::openCreationWizard,
        onCloseCreationWizard = viewModel::closeCreationWizard,
        onCloseDetail = viewModel::closeDetail,
        onSelectPersonalTracker = viewModel::selectPersonalTracker,
        onStartEditPersonal = viewModel::startEditPersonalTracker,
        onCancelCreatePersonal = viewModel::cancelCreatePersonalMode,
        onSavePersonalTracker = viewModel::savePersonalTracker,
        onTogglePersonalEnabled = viewModel::togglePersonalTrackerEnabled,
        onDeletePersonalTracker = viewModel::deletePersonalTracker,
        onMarkPersonalTodayCompleted = viewModel::markPersonalTodayCompleted,
        onMarkPersonalDateCompleted = viewModel::markPersonalDateCompleted,
        onUndoPersonalTodayCompletion = viewModel::undoPersonalTodayCompletion,
        onSelectGroupTracker = viewModel::selectGroupTracker,
        onSelectGroupDate = viewModel::selectGroupDate,
        onStartEditGroup = viewModel::startEditGroupTracker,
        onCancelCreateGroup = viewModel::cancelCreateGroupMode,
        onCreateGroupTracker = viewModel::createGroupTracker,
        onUpdateGroupTracker = viewModel::updateGroupTracker,
        onJoinGroupByCode = { code, pos -> viewModel.joinGroupByCode(code, pos) },
        onReorderGroupMembers = viewModel::reorderActiveGroupMemberPositions,
        onToggleGroupEnabled = viewModel::toggleGroupTrackerEnabled,
        onLeaveGroupById = viewModel::leaveGroupById,
        onDeleteGroupById = viewModel::deleteGroupById,
        onToggleGroupMemberAdmin = viewModel::toggleGroupMemberAdmin,
        onMarkGroupTodayCompleted = viewModel::markGroupTodayCompleted,
        onMarkGroupDateCompleted = viewModel::markGroupDateCompleted,
        onUndoGroupTodayCompletion = viewModel::undoGroupTodayCompletion,
        onUndoGroupDateCompletion = viewModel::undoGroupDateCompletion,
        onPreviousMonth = viewModel::showPreviousMonth,
        onNextMonth = viewModel::showNextMonth,
        onJumpToMonth = viewModel::jumpToMonth,
        themeSettings = themeSettings,
        onSelectThemeMode = onSelectThemeMode,
        onSelectSecondaryTone = onSelectSecondaryTone,
        onToggleGradient = onToggleGradient,
        onUpdateUiCustomization = onUpdateUiCustomization,
        onResetModeUiCustomization = onResetModeUiCustomization,
        onResetAllUiCustomizations = onResetAllUiCustomizations,
        onRequestGoogleSignIn = {
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onAuthError = { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                scope = scope
            )
        },
        onSignOut = {
            signOutUser(
                credentialManager = credentialManager,
                scope = scope
            )
        }
    )
}
