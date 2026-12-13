package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocumentsCatalog
import com.example.data.model.LiteraryPost
import com.example.data.model.ReportContentType
import com.example.data.model.ReportDialogRequest
import com.example.data.repository.LiteraryRepository
import com.example.messaging.NotificationHelper
import com.example.messaging.PushTokenManager
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.linkEmailPasswordToCurrentUser
import com.example.ui.auth.linkGoogleToCurrentUser
import com.example.ui.auth.linkedProviderIds
import com.example.ui.auth.sendCurrentUserEmailVerification
import com.example.ui.auth.sendPasswordReset
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AccountSafetyStatusScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthorDetailScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CompleteGoogleProfileDialog
import com.example.ui.screens.ComposeScreen
import com.example.ui.screens.ConsentGateLoadingScreen
import com.example.ui.screens.ConsentScreen
import com.example.ui.screens.CopyrightComplaintDialog
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.FollowConnectionsScreen
import com.example.ui.screens.LegalDocumentViewerDialog
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostReaderScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SafetyReportConfirmationDialog
import com.example.ui.screens.SafetyReportDialog
import com.example.ui.theme.JagrutiPatrikaTheme
import com.example.ui.viewmodel.JagrutiViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.storage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object Routes {
    const val FEED = "feed"
    const val DISCOVER = "discover"
    const val WRITE = "write"
    const val MESSAGES = "messages"
    const val PROFILE = "profile"
    const val ADMIN = "admin"
    const val NOTIFICATIONS = "notifications"
    const val NOTIFICATION_SETTINGS = "notification_settings"
    const val SAFETY_CENTER = "safety_center"
    const val READER = "reader/{postId}"
    const val AUTHOR = "author/{authorId}"
    const val CONNECTIONS = "connections/{authorId}/{initialTab}"
    const val CHAT = "chat/{conversationId}"

    fun reader(postId: String) = "reader/$postId"
    fun author(authorId: String) = "author/$authorId"
    fun connections(authorId: String, initialTab: Int) = "connections/$authorId/$initialTab"
    fun chat(conversationId: String) = "chat/$conversationId"
}

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topDestinations = listOf(
    TopDestination(
        route = Routes.FEED,
        labelRes = R.string.nav_feed,
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_feed"
    ),
    TopDestination(
        route = Routes.DISCOVER,
        labelRes = R.string.nav_discover,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_discover"
    ),
    TopDestination(
        route = Routes.WRITE,
        labelRes = R.string.nav_write,
        selectedIcon = Icons.Filled.EditNote,
        unselectedIcon = Icons.Outlined.EditNote,
        testTag = "nav_write"
    ),
    TopDestination(
        route = Routes.MESSAGES,
        labelRes = R.string.nav_messages,
        selectedIcon = Icons.Filled.Mail,
        unselectedIcon = Icons.Outlined.MailOutline,
        testTag = "nav_messages"
    ),
    TopDestination(
        route = Routes.PROFILE,
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_profile"
    )
)

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<Pair<String, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCache {
                    MemoryCache.Builder(applicationContext)
                        .maxSizePercent(0.25)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(applicationContext.cacheDir.resolve("jagruti_avatar_cache"))
                        .maxSizeBytes(25L * 1024L * 1024L)
                        .build()
                }
                .crossfade(true)
                .build()
        )
        NotificationHelper.createNotificationChannel(this)
        handleNotificationIntent(intent)

        setContent {
            JagrutiPatrikaTheme {
                AppNavigation(
                    pendingDeepLink = pendingDeepLink,
                    onConsumeDeepLink = { pendingDeepLink = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val (postId, notifId) = NotificationHelper.extractNotificationTarget(intent)
        if (!postId.isNullOrBlank()) {
            pendingDeepLink = postId to (notifId ?: postId)
            NotificationHelper.clearNotificationIntentExtras(intent)
        }
    }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    pendingDeepLink: Pair<String, String>? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    var adminLoginRequested by rememberSaveable { mutableStateOf(false) }
    var newGoogleUserRequested by rememberSaveable { mutableStateOf(false) }
    var registrationInProgress by remember { mutableStateOf(false) }
    var authRefreshTick by remember { mutableIntStateOf(0) }

    val user = currentUser
    if (user == null || registrationInProgress) {
        AuthScreen(
            onAuthSuccess = { isAdminLogin, isNewGoogle ->
                adminLoginRequested = isAdminLogin
                newGoogleUserRequested = isNewGoogle
            },
            onRegistrationBusyChange = { busy ->
                registrationInProgress = busy
            },
            auth = auth
        )
    } else {
        val linkedProviders = remember(user.uid, authRefreshTick) { user.linkedProviderIds() }
        val authPhotoUrl = remember(user.uid, authRefreshTick, linkedProviders) {
            user.providerData.firstOrNull { it.providerId == "google.com" }?.photoUrl?.toString()
                ?: if ("google.com" in linkedProviders) user.photoUrl?.toString() else null
        }
        val isEmailVerifiedLive = remember(user.uid, authRefreshTick) { user.isEmailVerified }
        key(user.uid) {
            JagrutiMainShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email,
                userPhotoUrl = authPhotoUrl,
                isEmailVerified = isEmailVerifiedLive,
                linkedProviders = linkedProviders,
                requireUsernameConfirmationIfNew = newGoogleUserRequested,
                startInAdminPanel = adminLoginRequested,
                pendingDeepLink = pendingDeepLink,
                onConsumeDeepLink = onConsumeDeepLink,
                onConsumeAdminLoginRequest = { adminLoginRequested = false },
                onConsumeNewGoogleUser = { newGoogleUserRequested = false },
                onRefreshAuthUser = { authRefreshTick++ },
                onSignOut = {
                    adminLoginRequested = false
                    newGoogleUserRequested = false
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
fun JagrutiMainShell(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    isEmailVerified: Boolean,
    linkedProviders: List<String>,
    requireUsernameConfirmationIfNew: Boolean,
    startInAdminPanel: Boolean,
    pendingDeepLink: Pair<String, String>?,
    onConsumeDeepLink: () -> Unit,
    onConsumeAdminLoginRequest: () -> Unit,
    onConsumeNewGoogleUser: () -> Unit,
    onRefreshAuthUser: () -> Unit,
    onSignOut: () -> Unit
) {
    val viewModel: JagrutiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JagrutiViewModel(
                    repository = LiteraryRepository(
                        db = db,
                        auth = Firebase.auth,
                        storage = Firebase.storage
                    ),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    isEmailVerified = isEmailVerified,
                    userPhotoUrl = userPhotoUrl,
                    autoSyncEmailPhoto = true,
                    authProviders = linkedProviders,
                    requireUsernameConfirmationIfNew = requireUsernameConfirmationIfNew
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val deviceId = remember(context) { PushTokenManager.getOrCreateDeviceId(context) }
    val deviceLabel = remember { PushTokenManager.deviceLabel() }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val showChrome = currentRoute in setOf(
        Routes.FEED,
        Routes.DISCOVER,
        Routes.WRITE,
        Routes.MESSAGES,
        Routes.PROFILE,
        Routes.ADMIN
    )

    val activeDestinations = remember(isAdminUser) {
        if (isAdminUser) {
            topDestinations + TopDestination(
                route = Routes.ADMIN,
                labelRes = R.string.nav_admin,
                selectedIcon = Icons.Filled.AdminPanelSettings,
                unselectedIcon = Icons.Outlined.AdminPanelSettings,
                testTag = "nav_admin"
            )
        } else {
            topDestinations
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val legalDocumentsState by viewModel.legalDocumentsState.collectAsStateWithLifecycle()
    val consentStatusState by viewModel.consentStatusState.collectAsStateWithLifecycle()
    val consentRecords by viewModel.consentRecords.collectAsStateWithLifecycle()
    val consentRequirementState by viewModel.consentRequirementState.collectAsStateWithLifecycle()
    val termsRevisions by viewModel.termsRevisions.collectAsStateWithLifecycle()
    val privacyRevisions by viewModel.privacyRevisions.collectAsStateWithLifecycle()
    val guidelinesRevisions by viewModel.guidelinesRevisions.collectAsStateWithLifecycle()

    val resolvedLegalDocs = (legalDocumentsState as? UiState.Success)?.data
        ?: LegalDocumentsCatalog.defaultBundle()
    val currentConsentStatus = (consentStatusState as? UiState.Success)?.data
    val pendingGoogleProfile = myProfile
    val needsGoogleUsername = pendingGoogleProfile != null && !pendingGoogleProfile.usernameConfirmed
    val consentGatePassed = !needsGoogleUsername &&
        consentRequirementState is UiState.Success &&
        !(consentRequirementState as UiState.Success).data.requiresConsentScreen

    LaunchedEffect(startInAdminPanel, isAdminUser, consentGatePassed) {
        if (startInAdminPanel && consentGatePassed) {
            if (isAdminUser) {
                onConsumeAdminLoginRequest()
                navController.navigate(Routes.ADMIN) {
                    popUpTo(Routes.FEED) { saveState = true }
                    launchSingleTop = true
                }
            } else if (!viewModel.isPrimaryAdmin) {
                // Wait briefly? If non-primary admin doc doesn't exist, notify gently
                kotlinx.coroutines.delay(900)
                if (!viewModel.isAdminUser.value) {
                    onConsumeAdminLoginRequest()
                    snackbarHostState.showSnackbar(
                        "Signed in as ${userEmail ?: "member"}. Admin Panel requires an authorized Editorial Admin Google account."
                    )
                }
            }
        }
    }

    val myFollowersState by viewModel.myFollowersState.collectAsStateWithLifecycle()
    val myFollowingState by viewModel.myFollowingState.collectAsStateWithLifecycle()
    val filteredFeedState by viewModel.filteredFeedState.collectAsStateWithLifecycle()
    val allPostsState by viewModel.allPostsState.collectAsStateWithLifecycle()
    val publishedPostCountsByAuthor by viewModel.publishedPostCountsByAuthor.collectAsStateWithLifecycle()
    val myPostsState by viewModel.myPostsState.collectAsStateWithLifecycle()
    val authorsState by viewModel.authorsDirectoryState.collectAsStateWithLifecycle()
    val authorsById by viewModel.authorsById.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val totalUnreadMessages by viewModel.totalUnreadMessages.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val blockedAuthorIds by viewModel.blockedAuthorIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val bookmarksList by viewModel.bookmarksList.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedPostIds.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFeedFilter.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val photoUploadState by viewModel.photoUploadState.collectAsStateWithLifecycle()
    val myReports by viewModel.myReports.collectAsStateWithLifecycle()
    val adminReports by viewModel.adminReports.collectAsStateWithLifecycle()
    val adminUserReports by viewModel.adminUserReports.collectAsStateWithLifecycle()
    val adminPostsState by viewModel.adminPostsState.collectAsStateWithLifecycle()
    val adminMembers by viewModel.adminMembers.collectAsStateWithLifecycle()
    val adminDraftAnnouncements by viewModel.adminDraftAnnouncements.collectAsStateWithLifecycle()
    val adminSentNotifications by viewModel.adminSentNotifications.collectAsStateWithLifecycle()
    val notificationPreferences by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val userDevices by viewModel.userDevices.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()

    val mySafetyState by viewModel.mySafetyState.collectAsStateWithLifecycle()
    val myModerationActions by viewModel.myModerationActions.collectAsStateWithLifecycle()
    val myAppeals by viewModel.myAppeals.collectAsStateWithLifecycle()
    val mySafetyNotifications by viewModel.mySafetyNotifications.collectAsStateWithLifecycle()
    val unreadSafetyNotificationsCount by viewModel.unreadSafetyNotificationsCount.collectAsStateWithLifecycle()
    val mySafetyReports by viewModel.mySafetyReports.collectAsStateWithLifecycle()
    val myCopyrightComplaints by viewModel.myCopyrightComplaints.collectAsStateWithLifecycle()
    val myModeratedPosts by viewModel.myModeratedPosts.collectAsStateWithLifecycle()
    val allAuthorsForAdminState by viewModel.allAuthorsForAdminState.collectAsStateWithLifecycle()
    val adminSafetyReports by viewModel.adminSafetyReports.collectAsStateWithLifecycle()
    val adminCopyrightComplaints by viewModel.adminCopyrightComplaints.collectAsStateWithLifecycle()
    val adminModerationAppeals by viewModel.adminModerationAppeals.collectAsStateWithLifecycle()
    val adminModerationAuditLogs by viewModel.adminModerationAuditLogs.collectAsStateWithLifecycle()

    var hasOsNotificationPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context, isEmailVerified) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOsNotificationPermission = NotificationHelper.hasNotificationPermission(context)
                if (!isEmailVerified) {
                    scope.launch {
                        runCatching { Firebase.auth.currentUser?.reload()?.await() }
                        onRefreshAuthUser()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(linkedProviders, isEmailVerified) {
        viewModel.syncLinkedAuthState(
            providers = linkedProviders,
            email = userEmail,
            emailVerified = isEmailVerified
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsNotificationPermission = granted || NotificationHelper.hasNotificationPermission(context)
        if (granted) {
            scope.launch {
                val token = PushTokenManager.fetchCurrentFcmToken()
                if (!token.isNullOrBlank()) {
                    viewModel.registerDeviceToken(deviceId, token, deviceLabel)
                }
                PushTokenManager.syncTopicSubscription(notificationPreferences.pushEnabled)
            }
        }
    }

    LaunchedEffect(currentUserId) {
        NotificationHelper.createNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            val pushPrefs = context.getSharedPreferences("jagruti_push_prefs", Context.MODE_PRIVATE)
            val key = "permission_prompted_$currentUserId"
            if (!pushPrefs.getBoolean(key, false)) {
                pushPrefs.edit().putBoolean(key, true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(currentUserId, notificationPreferences.pushEnabled) {
        PushTokenManager.setPushEnabledLocally(context, currentUserId, notificationPreferences.pushEnabled)
        PushTokenManager.syncTopicSubscription(notificationPreferences.pushEnabled)
        val token = PushTokenManager.fetchCurrentFcmToken()
        if (!token.isNullOrBlank()) {
            viewModel.registerDeviceToken(deviceId, token, deviceLabel)
        }
    }

    LaunchedEffect(pendingDeepLink, consentGatePassed) {
        if (!consentGatePassed) return@LaunchedEffect
        val target = pendingDeepLink ?: return@LaunchedEffect
        val (postId, notifId) = target
        viewModel.markNotificationRead(notifId)
        onConsumeDeepLink()
        navController.navigate(Routes.reader(postId)) {
            launchSingleTop = true
        }
    }

    val openNotificationsScreen: () -> Unit = {
        navController.navigate(Routes.NOTIFICATIONS) {
            launchSingleTop = true
        }
    }

    val openSafetyCenterScreen: () -> Unit = {
        navController.navigate(Routes.SAFETY_CENTER) {
            launchSingleTop = true
        }
    }

    val handleSignOut: () -> Unit = {
        scope.launch {
            withContext(NonCancellable) {
                viewModel.removeDeviceTokenOnSignOut(deviceId)
                PushTokenManager.syncTopicSubscription(false)
            }
            onSignOut()
        }
    }

    var pendingSafetyReportRequest by remember { mutableStateOf<ReportDialogRequest?>(null) }
    var safetyReportError by remember { mutableStateOf<String?>(null) }
    var confirmedSafetyReport by remember { mutableStateOf<Pair<String, ReportContentType>?>(null) }
    var copyrightComplaintTarget by remember { mutableStateOf<ReportDialogRequest?>(null) }
    var copyrightComplaintError by remember { mutableStateOf<String?>(null) }
    var viewingLegalDocType by remember { mutableStateOf<LegalDocType?>(null) }

    val openPostSafetyReport: (LiteraryPost) -> Unit = { post ->
        safetyReportError = null
        pendingSafetyReportRequest = ReportDialogRequest(
            contentType = ReportContentType.fromPost(post),
            contentId = post.id,
            reportedUserId = post.authorId,
            reportedUserName = post.authorName,
            reportedUserHandle = post.authorHandle,
            contentPreview = post.title.ifBlank { post.body.take(90) },
            postId = post.id
        )
    }

    when {
        needsGoogleUsername -> {
            ConsentGateLoadingScreen(
                isError = false,
                errorMessage = null,
                onRetry = {},
                onSignOut = handleSignOut
            )
        }
        consentRequirementState is UiState.Loading -> {
            ConsentGateLoadingScreen(
                isError = false,
                errorMessage = null,
                onRetry = {},
                onSignOut = handleSignOut
            )
        }
        consentRequirementState is UiState.Error -> {
            ConsentGateLoadingScreen(
                isError = true,
                errorMessage = (consentRequirementState as UiState.Error).message,
                onRetry = viewModel::retryLegalStreams,
                onSignOut = handleSignOut
            )
        }
        (consentRequirementState as? UiState.Success)?.data?.requiresConsentScreen == true -> {
            val req = (consentRequirementState as UiState.Success).data
            ConsentScreen(
                legalDocuments = resolvedLegalDocs,
                requirement = req,
                consentStatus = currentConsentStatus,
                userEmail = userEmail,
                linkedProviders = linkedProviders,
                isBusy = isBusy,
                onOpenDocument = { docType -> viewingLegalDocType = docType },
                onSubmitConsent = { termsAccepted, guidelinesAccepted, privacyAcknowledged ->
                    viewModel.submitUserConsent(
                        termsAccepted = termsAccepted,
                        guidelinesAccepted = guidelinesAccepted,
                        privacyAcknowledged = privacyAcknowledged
                    )
                },
                onSignOut = handleSignOut,
                onFeedbackMessage = viewModel::notifyMessage,
                snackbarHostState = snackbarHostState
            )
        }
        else -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == Routes.FEED) {
                    FloatingActionButton(
                        onClick = { navController.navigate(Routes.WRITE) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_write")
                    ) {
                        Icon(Icons.Filled.EditNote, contentDescription = "Compose literary post")
                    }
                }
            },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        val compactLabel = activeDestinations.size > 5
                        activeDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(Routes.FEED) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    DestinationNavIcon(
                                        dest = dest,
                                        selected = selected,
                                        unreadCount = totalUnreadMessages
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        fontSize = if (compactLabel) 10.sp else 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        activeDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(Routes.FEED) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    DestinationNavIcon(
                                        dest = dest,
                                        selected = selected,
                                        unreadCount = totalUnreadMessages
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.FEED,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.FEED) {
                        FeedScreen(
                            postsState = filteredFeedState,
                            authorsById = authorsById,
                            selectedFilter = selectedFilter,
                            selectedLanguage = selectedLanguage,
                            bookmarkedIds = bookmarkedIds,
                            currentUserId = currentUserId,
                            onSelectFilter = viewModel::selectFeedFilter,
                            onSelectLanguage = viewModel::selectLanguage,
                            onOpenReader = { postId -> navController.navigate(Routes.reader(postId)) },
                            onOpenAuthor = { authorId -> navController.navigate(Routes.author(authorId)) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onReportPost = openPostSafetyReport,
                            onNavigateToWrite = { navController.navigate(Routes.WRITE) },
                            unreadNotificationsCount = unreadNotificationsCount,
                            onOpenNotifications = openNotificationsScreen,
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            safetyState = mySafetyState,
                            unreadSafetyCount = unreadSafetyNotificationsCount,
                            moderatedWorksCount = myModeratedPosts.size,
                            onOpenSafetyCenter = openSafetyCenterScreen
                        )
                    }

                    composable(Routes.DISCOVER) {
                        DiscoverScreen(
                            query = searchQuery,
                            authorsState = authorsState,
                            authorsById = authorsById,
                            postsState = allPostsState,
                            publishedPostCountsByAuthor = publishedPostCountsByAuthor,
                            followingIds = followingIds,
                            bookmarkedIds = bookmarkedIds,
                            currentUserId = currentUserId,
                            onQueryChange = viewModel::updateSearchQuery,
                            onOpenAuthor = { authorId -> navController.navigate(Routes.author(authorId)) },
                            onToggleFollow = viewModel::toggleFollow,
                            onMessageAuthor = { author ->
                                viewModel.startConversationWith(author) { convId ->
                                    navController.navigate(Routes.chat(convId))
                                }
                            },
                            onOpenReader = { postId -> navController.navigate(Routes.reader(postId)) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onReportPost = openPostSafetyReport,
                            unreadNotificationsCount = unreadNotificationsCount,
                            onOpenNotifications = openNotificationsScreen,
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            safetyState = mySafetyState,
                            unreadSafetyCount = unreadSafetyNotificationsCount,
                            moderatedWorksCount = myModeratedPosts.size,
                            onOpenSafetyCenter = openSafetyCenterScreen
                        )
                    }

                    composable(Routes.WRITE) {
                        ComposeScreen(
                            isBusy = isBusy,
                            isAdminUser = isAdminUser,
                            onShowMessage = viewModel::notifyMessage,
                            onPublish = { postType, category, language, title, body, tagsRaw, notifyAllAuthors ->
                                viewModel.publishLiteraryWork(
                                    postType = postType,
                                    category = category,
                                    language = language,
                                    title = title,
                                    body = body,
                                    tagsRaw = tagsRaw,
                                    notifyAllAuthors = notifyAllAuthors,
                                    onPublished = { postId ->
                                        navController.navigate(Routes.reader(postId)) {
                                            popUpTo(Routes.FEED) { inclusive = false }
                                        }
                                    }
                                )
                            },
                            safetyState = mySafetyState,
                            unreadSafetyCount = unreadSafetyNotificationsCount,
                            onOpenSafetyCenter = openSafetyCenterScreen
                        )
                    }

                    composable(Routes.MESSAGES) {
                        MessagesScreen(
                            conversationsState = conversationsState,
                            authorsState = authorsState,
                            authorsById = authorsById,
                            blockedAuthorIds = blockedAuthorIds,
                            currentUserId = currentUserId,
                            isBusy = isBusy,
                            onOpenConversation = { convId ->
                                navController.navigate(Routes.chat(convId))
                            },
                            onStartConversationWithAuthor = { author ->
                                viewModel.startConversationWith(author) { convId ->
                                    navController.navigate(Routes.chat(convId))
                                }
                            },
                            unreadNotificationsCount = unreadNotificationsCount,
                            onOpenNotifications = openNotificationsScreen,
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            safetyState = mySafetyState,
                            unreadSafetyCount = unreadSafetyNotificationsCount,
                            onOpenSafetyCenter = openSafetyCenterScreen
                        )
                    }

                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            myProfile = myProfile,
                            myPostsState = myPostsState,
                            myFollowersState = myFollowersState,
                            myFollowingState = myFollowingState,
                            bookmarks = bookmarksList,
                            myReports = myReports,
                            adminReports = adminReports,
                            blockedUsers = blockedUsers,
                            isAdminUser = isAdminUser,
                            isBusy = isBusy,
                            photoUploadState = photoUploadState,
                            emailPhotoUrl = viewModel.emailPhotoUrl,
                            bookmarkedIds = bookmarkedIds,
                            onUpdateProfile = { name, odiaName, handle, role, bio, loc, onErr, done ->
                                viewModel.updateProfile(name, odiaName, handle, role, bio, loc, onErr, done)
                            },
                            onUseEmailProfilePhoto = viewModel::useEmailProfilePhoto,
                            onSelectDefaultAvatar = { avatarType -> viewModel.selectDefaultAvatar(avatarType) },
                            onUploadProfilePhoto = viewModel::uploadProfilePhoto,
                            onRemoveProfilePhoto = viewModel::removeProfilePhoto,
                            onClearPhotoError = viewModel::clearPhotoUploadError,
                            onUnblockAuthor = viewModel::unblockAuthor,
                            onNotifyMessage = viewModel::notifyMessage,
                            onOpenConnections = { initialTab ->
                                navController.navigate(Routes.connections(currentUserId, initialTab))
                            },
                            onOpenReader = { postId -> navController.navigate(Routes.reader(postId)) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onModerateReport = viewModel::moderateReport,
                            onNavigateToWrite = { navController.navigate(Routes.WRITE) },
                            onOpenAdminPanel = {
                                navController.navigate(Routes.ADMIN) {
                                    popUpTo(Routes.FEED) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onSignOut = handleSignOut,
                            unreadNotificationsCount = unreadNotificationsCount,
                            pushNotificationsEnabled = notificationPreferences.pushEnabled,
                            onOpenNotifications = openNotificationsScreen,
                            onOpenNotificationSettings = {
                                navController.navigate(Routes.NOTIFICATION_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            userEmail = userEmail,
                            isEmailVerified = isEmailVerified,
                            linkedProviders = linkedProviders,
                            onLinkGoogle = {
                                linkGoogleToCurrentUser(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onLinked = { linked ->
                                        val linkedIds = linked.linkedProviderIds()
                                        val linkedGooglePhoto = linked.providerData
                                            .firstOrNull { it.providerId == "google.com" }
                                            ?.photoUrl
                                            ?.toString()
                                            ?: if ("google.com" in linkedIds) linked.photoUrl?.toString() else null
                                        viewModel.syncLinkedAuthState(
                                            providers = linkedIds,
                                            email = linked.email,
                                            emailVerified = linked.isEmailVerified,
                                            googlePhotoUrl = linkedGooglePhoto
                                        )
                                        onRefreshAuthUser()
                                        viewModel.notifyMessage("Google account linked cleanly to your author profile.")
                                    },
                                    onError = { msg -> viewModel.notifyMessage(msg) }
                                )
                            },
                            onLinkPassword = { pass, confirm, onErr, done ->
                                scope.launch {
                                    linkEmailPasswordToCurrentUser(pass, confirm)
                                        .onSuccess { linked ->
                                            viewModel.syncLinkedAuthState(
                                                providers = linked.linkedProviderIds(),
                                                email = linked.email,
                                                emailVerified = linked.isEmailVerified
                                            )
                                            onRefreshAuthUser()
                                            viewModel.notifyMessage("Email & Password sign-in linked to your account.")
                                            done()
                                        }
                                        .onFailure { err ->
                                            onErr(err.localizedMessage ?: "Failed to link password sign-in.")
                                        }
                                }
                            },
                            onSendVerificationEmail = {
                                scope.launch {
                                    sendCurrentUserEmailVerification()
                                        .onSuccess {
                                            viewModel.notifyMessage("Verification email sent to ${userEmail ?: "your email"}.")
                                        }
                                        .onFailure { err ->
                                            viewModel.notifyMessage(err.localizedMessage ?: "Could not send verification email.")
                                        }
                                }
                            },
                            onSendPasswordResetEmail = {
                                val targetEmail = userEmail.orEmpty()
                                scope.launch {
                                    sendPasswordReset(targetEmail)
                                        .onSuccess {
                                            viewModel.notifyMessage("Password reset link sent to $targetEmail.")
                                        }
                                        .onFailure { err ->
                                            viewModel.notifyMessage(err.localizedMessage ?: "Could not send password reset email.")
                                        }
                                }
                            },
                            legalDocuments = resolvedLegalDocs,
                            consentStatus = currentConsentStatus,
                            consentRecords = consentRecords,
                            onOpenLegalDoc = { docType -> viewingLegalDocType = docType },
                            safetyState = mySafetyState,
                            unreadSafetyNotificationsCount = unreadSafetyNotificationsCount,
                            moderatedWorksCount = myModeratedPosts.size,
                            onOpenSafetyCenter = openSafetyCenterScreen,
                            onOpenCopyrightForm = {
                                copyrightComplaintError = null
                                copyrightComplaintTarget = ReportDialogRequest(
                                    contentType = ReportContentType.ARTICLE,
                                    contentId = "",
                                    reportedUserId = "",
                                    reportedUserName = "",
                                    reportedUserHandle = "",
                                    contentPreview = ""
                                )
                            }
                        )
                    }

                    composable(Routes.ADMIN) {
                        AdminPanelScreen(
                            isPrimaryAdmin = viewModel.isPrimaryAdmin,
                            adminEmail = userEmail,
                            postsState = adminPostsState,
                            reports = adminReports,
                            userReports = adminUserReports,
                            authorsState = allAuthorsForAdminState,
                            adminMembers = adminMembers,
                            adminDraftAnnouncements = adminDraftAnnouncements,
                            adminSentNotifications = adminSentNotifications,
                            unreadNotificationsCount = unreadNotificationsCount,
                            isBusy = isBusy,
                            currentUserId = currentUserId,
                            onOpenReader = { postId -> navController.navigate(Routes.reader(postId)) },
                            onOpenAuthor = { authorId -> navController.navigate(Routes.author(authorId)) },
                            onOpenNotifications = openNotificationsScreen,
                            onModerateReport = viewModel::moderateReport,
                            onModerateUserReport = viewModel::moderateUserReport,
                            onSetPostStatus = viewModel::setPostModerationStatus,
                            onDeletePostAsAdmin = viewModel::deletePostAsAdmin,
                            onGrantAdmin = viewModel::grantAdmin,
                            onRevokeAdmin = viewModel::revokeAdmin,
                            onSetAuthorVerification = viewModel::setAuthorVerification,
                            onPublishAnnouncement = { announcementType, language, title, body, tagsRaw, saveAsDraft, notifyAllAuthors, existingDraft, onDone ->
                                viewModel.publishAdminAnnouncement(
                                    announcementType = announcementType,
                                    language = language,
                                    title = title,
                                    body = body,
                                    tagsRaw = tagsRaw,
                                    saveAsDraft = saveAsDraft,
                                    notifyAllAuthors = notifyAllAuthors,
                                    existingDraft = existingDraft,
                                    onDone = { _ -> onDone() }
                                )
                            },
                            legalDocuments = resolvedLegalDocs,
                            termsRevisions = termsRevisions,
                            privacyRevisions = privacyRevisions,
                            guidelinesRevisions = guidelinesRevisions,
                            onPublishLegalDocument = { docType, title, version, effectiveDate, content, summaryOfChanges, requiresReacceptance, onDone ->
                                viewModel.publishLegalDocument(
                                    docType = docType,
                                    title = title,
                                    version = version,
                                    effectiveDate = effectiveDate,
                                    content = content,
                                    summaryOfChanges = summaryOfChanges,
                                    requiresReacceptance = requiresReacceptance,
                                    onSuccess = onDone
                                )
                            },
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            safetyReports = adminSafetyReports,
                            copyrightComplaints = adminCopyrightComplaints,
                            moderationAppeals = adminModerationAppeals,
                            auditLogs = adminModerationAuditLogs,
                            onUpdateSafetyReport = { report, newStatus, newPriority, reason ->
                                viewModel.updateSafetyReport(report, newStatus, newPriority, reason)
                            },
                            onModeratePostWithReason = { postId, postTitle, authorId, previousStatus, newStatus, reason, relatedReportId ->
                                viewModel.moderatePostWithReason(
                                    postId = postId,
                                    postTitle = postTitle,
                                    authorId = authorId,
                                    previousStatus = previousStatus,
                                    newStatus = newStatus,
                                    reason = reason,
                                    relatedReportId = relatedReportId
                                )
                            },
                            onDeleteReportedCommentWithAudit = { postId, commentId, commentAuthorId, reason, relatedReportId ->
                                viewModel.deleteReportedCommentWithAudit(
                                    postId = postId,
                                    commentId = commentId,
                                    commentAuthorId = commentAuthorId,
                                    reason = reason,
                                    relatedReportId = relatedReportId
                                )
                            },
                            onApplyAccountModerationAction = { targetUserId, actionType, reason, durationDays, relatedReportId, relatedPostId, relatedComplaintId ->
                                viewModel.applyAccountModerationAction(
                                    targetUserId = targetUserId,
                                    actionType = actionType,
                                    reason = reason,
                                    durationDays = durationDays,
                                    relatedReportId = relatedReportId,
                                    relatedPostId = relatedPostId,
                                    relatedComplaintId = relatedComplaintId
                                )
                            },
                            onRestoreAccountStanding = { targetUserId, reason ->
                                viewModel.restoreAccountStanding(targetUserId, reason)
                            },
                            onReviewCopyrightComplaint = { complaint, newStatus, adminNotes ->
                                viewModel.reviewCopyrightComplaint(complaint, newStatus, adminNotes)
                            },
                            onDecideModerationAppeal = { appeal, decision, decisionReason ->
                                viewModel.decideModerationAppeal(appeal, decision, decisionReason)
                            }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notificationsState = notificationsState,
                            unreadCount = unreadNotificationsCount,
                            pushEnabled = notificationPreferences.pushEnabled,
                            onBack = { navController.popBackStack() },
                            onOpenSettings = {
                                navController.navigate(Routes.NOTIFICATION_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenNotificationPost = { item ->
                                viewModel.markNotificationRead(item.id)
                                navController.navigate(Routes.reader(item.postId))
                            },
                            onMarkNotificationRead = viewModel::markNotificationRead,
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            authorsById = authorsById,
                            unreadSafetyCount = unreadSafetyNotificationsCount,
                            totalSafetyNotificationsCount = mySafetyNotifications.size,
                            onOpenSafetyCenter = openSafetyCenterScreen
                        )
                    }

                    composable(Routes.NOTIFICATION_SETTINGS) {
                        NotificationSettingsScreen(
                            preferences = notificationPreferences,
                            userDevices = userDevices,
                            currentDeviceId = deviceId,
                            hasOsPermission = hasOsNotificationPermission,
                            onRequestOsPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenSystemSettings = {
                                val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                runCatching {
                                    context.startActivity(settingsIntent)
                                }.onFailure {
                                    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    runCatching { context.startActivity(fallback) }
                                }
                            },
                            onTogglePushNotifications = { enabled ->
                                viewModel.setPushNotificationsEnabled(enabled, deviceId)
                                PushTokenManager.setPushEnabledLocally(context, currentUserId, enabled)
                                scope.launch {
                                    PushTokenManager.syncTopicSubscription(enabled)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.SAFETY_CENTER) {
                        AccountSafetyStatusScreen(
                            safetyState = mySafetyState,
                            moderationActions = myModerationActions,
                            moderatedPosts = myModeratedPosts,
                            appeals = myAppeals,
                            safetyNotifications = mySafetyNotifications,
                            myReports = mySafetyReports,
                            myCopyrightComplaints = myCopyrightComplaints,
                            blockedUsers = blockedUsers,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onMarkSafetyNotificationRead = viewModel::markSafetyNotificationRead,
                            onOpenReader = { postId -> navController.navigate(Routes.reader(postId)) },
                            onUnblockAuthor = viewModel::unblockAuthor,
                            onOpenCopyrightForm = {
                                copyrightComplaintError = null
                                copyrightComplaintTarget = ReportDialogRequest(
                                    contentType = ReportContentType.ARTICLE,
                                    contentId = "",
                                    reportedUserId = "",
                                    reportedUserName = "",
                                    reportedUserHandle = "",
                                    contentPreview = ""
                                )
                            },
                            onSubmitAppeal = { appealType, explanation, actionId, postId, complaintId, evidenceRef, goodFaith, onDone, onError ->
                                viewModel.submitModerationAppeal(
                                    appealType = appealType,
                                    explanation = explanation,
                                    actionId = actionId,
                                    postId = postId,
                                    complaintId = complaintId,
                                    evidenceReference = evidenceRef,
                                    goodFaithStatement = goodFaith,
                                    onSuccess = { onDone() },
                                    onError = onError
                                )
                            }
                        )
                    }

                    composable(
                        route = Routes.READER,
                        arguments = listOf(navArgument("postId") { type = NavType.StringType })
                    ) { entry ->
                        val postId = entry.arguments?.getString("postId") ?: ""
                        LaunchedEffect(postId) { viewModel.setActivePost(postId) }

                        val postState by viewModel.activePostState.collectAsStateWithLifecycle()
                        val commentsState by viewModel.activePostComments.collectAsStateWithLifecycle()
                        val isAppreciated by viewModel.activePostAppreciated.collectAsStateWithLifecycle()

                        PostReaderScreen(
                            postState = postState,
                            commentsState = commentsState,
                            authorsById = authorsById,
                            isAppreciated = isAppreciated,
                            isBookmarked = postId in bookmarkedIds,
                            currentUserId = currentUserId,
                            isAdminUser = isAdminUser,
                            onBack = { navController.popBackStack() },
                            onOpenAuthor = { authorId -> navController.navigate(Routes.author(authorId)) },
                            onToggleAppreciation = viewModel::toggleAppreciation,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onAddComment = viewModel::addComment,
                            onDeleteComment = viewModel::deleteComment,
                            onEditPost = { post, newTitle, newBody ->
                                viewModel.updateLiteraryWork(
                                    postId = post.id,
                                    title = newTitle,
                                    body = newBody,
                                    category = post.category,
                                    language = post.language,
                                    tagsRaw = post.tags.joinToString(", "),
                                    status = post.status
                                )
                            },
                            onDeletePost = { id ->
                                viewModel.deletePost(id) {
                                    navController.popBackStack()
                                }
                            },
                            onSubmitReport = viewModel::submitReport,
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            safetyState = mySafetyState,
                            onOpenSafetyCenter = openSafetyCenterScreen,
                            onRequestSafetyReport = { req ->
                                safetyReportError = null
                                pendingSafetyReportRequest = req
                            },
                            onOpenCopyrightForm = { req ->
                                copyrightComplaintError = null
                                copyrightComplaintTarget = req
                            }
                        )
                    }

                    composable(
                        route = Routes.AUTHOR,
                        arguments = listOf(navArgument("authorId") { type = NavType.StringType })
                    ) { entry ->
                        val authorId = entry.arguments?.getString("authorId") ?: ""
                        LaunchedEffect(authorId) { viewModel.setActiveAuthor(authorId) }

                        val author by viewModel.inspectedAuthorProfile.collectAsStateWithLifecycle()
                        val authorPostsState by viewModel.inspectedAuthorPosts.collectAsStateWithLifecycle()
                        val authorFollowersState by viewModel.inspectedAuthorFollowersState.collectAsStateWithLifecycle()
                        val authorFollowingState by viewModel.inspectedAuthorFollowingState.collectAsStateWithLifecycle()

                        AuthorDetailScreen(
                            author = author,
                            postsState = authorPostsState,
                            followersState = authorFollowersState,
                            followingState = authorFollowingState,
                            isCurrentUser = authorId == currentUserId,
                            isFollowing = authorId in followingIds,
                            bookmarkedIds = bookmarkedIds,
                            currentUserId = currentUserId,
                            onBack = { navController.popBackStack() },
                            onToggleFollow = viewModel::toggleFollow,
                            onMessageAuthor = { targetAuthor ->
                                viewModel.startConversationWith(targetAuthor) { convId ->
                                    navController.navigate(Routes.chat(convId))
                                }
                            },
                            onOpenConnections = { initialTab ->
                                navController.navigate(Routes.connections(authorId, initialTab))
                            },
                            onOpenReader = { postId -> navController.navigate(Routes.reader(postId)) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onReportPost = openPostSafetyReport,
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            isBlockedByMe = authorId in blockedAuthorIds,
                            onOpenSafetyReport = { req ->
                                safetyReportError = null
                                pendingSafetyReportRequest = req
                            },
                            onOpenCopyrightForm = { req ->
                                copyrightComplaintError = null
                                copyrightComplaintTarget = req
                            },
                            onBlockAuthor = { targetId, targetName ->
                                viewModel.blockAuthor(targetId, targetName)
                            },
                            onUnblockAuthor = viewModel::unblockAuthor
                        )
                    }

                    composable(
                        route = Routes.CONNECTIONS,
                        arguments = listOf(
                            navArgument("authorId") { type = NavType.StringType },
                            navArgument("initialTab") { type = NavType.IntType }
                        )
                    ) { entry ->
                        val authorId = entry.arguments?.getString("authorId") ?: currentUserId
                        val initialTab = entry.arguments?.getInt("initialTab") ?: 0
                        LaunchedEffect(authorId) { viewModel.setConnectionsAuthor(authorId) }

                        val authorProfile by viewModel.connectionsAuthorProfile.collectAsStateWithLifecycle()
                        val followersState by viewModel.connectionsFollowersState.collectAsStateWithLifecycle()
                        val followingState by viewModel.connectionsFollowingState.collectAsStateWithLifecycle()

                        FollowConnectionsScreen(
                            authorId = authorId,
                            authorProfile = authorProfile ?: authorsById[authorId],
                            initialTab = initialTab,
                            followersState = followersState,
                            followingState = followingState,
                            myFollowingIds = followingIds,
                            currentUserId = currentUserId,
                            onBack = { navController.popBackStack() },
                            onOpenAuthor = { targetId ->
                                if (targetId != authorId) {
                                    navController.navigate(Routes.author(targetId))
                                }
                            },
                            onToggleFollow = viewModel::toggleFollow,
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") }
                        )
                    }

                    composable(
                        route = Routes.CHAT,
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { entry ->
                        val conversationId = entry.arguments?.getString("conversationId") ?: ""
                        LaunchedEffect(conversationId) { viewModel.setActiveConversation(conversationId) }

                        val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
                        val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
                        val isBlockedByPeer by viewModel.activePeerBlockedMe.collectAsStateWithLifecycle()

                        ChatScreen(
                            conversationId = conversationId,
                            conversation = activeConversation,
                            messagesState = messagesState,
                            authorsById = authorsById,
                            blockedAuthorIds = blockedAuthorIds,
                            isBlockedByPeer = isBlockedByPeer,
                            currentUserId = currentUserId,
                            onBack = {
                                viewModel.setActiveConversation(null)
                                navController.popBackStack()
                            },
                            onOpenAuthor = { authorId -> navController.navigate(Routes.author(authorId)) },
                            onMarkRead = { messages ->
                                viewModel.markActiveConversationRead(conversationId, messages)
                            },
                            onSendMessage = { text, onSent ->
                                viewModel.sendDirectMessage(conversationId, text, onSent)
                            },
                            onBlockAuthor = { authorId, authorName ->
                                viewModel.blockAuthor(authorId, authorName)
                            },
                            onUnblockAuthor = viewModel::unblockAuthor,
                            onReportAuthor = { authorId, authorName, reason, details ->
                                viewModel.reportAuthor(
                                    reportedUserId = authorId,
                                    reportedUserName = authorName,
                                    conversationId = conversationId,
                                    reason = reason,
                                    details = details
                                )
                            },
                            onVerifiedBadgeClick = { viewModel.notifyMessage("Verified Author – Jagruti Patrika") },
                            safetyState = mySafetyState,
                            onOpenSafetyCenter = openSafetyCenterScreen,
                            onRequestSafetyReport = { req ->
                                safetyReportError = null
                                pendingSafetyReportRequest = req
                            }
                        )
                    }
                }
            }
        }
    }
    }
    }

    val activeReportRequest = pendingSafetyReportRequest
    if (activeReportRequest != null) {
        SafetyReportDialog(
            request = activeReportRequest,
            isBusy = isBusy,
            errorMessage = safetyReportError,
            onDismiss = {
                safetyReportError = null
                pendingSafetyReportRequest = null
            },
            onSubmit = { reason, details ->
                safetyReportError = null
                viewModel.submitSafetyReport(
                    request = activeReportRequest,
                    reason = reason,
                    description = details,
                    onSuccess = { reportId ->
                        pendingSafetyReportRequest = null
                        confirmedSafetyReport = reportId to activeReportRequest.contentType
                    },
                    onError = { err ->
                        safetyReportError = err
                    }
                )
            }
        )
    }

    val activeConfirmedReport = confirmedSafetyReport
    if (activeConfirmedReport != null) {
        SafetyReportConfirmationDialog(
            reportId = activeConfirmedReport.first,
            contentType = activeConfirmedReport.second,
            onDismiss = { confirmedSafetyReport = null },
            onViewSafetyCenter = openSafetyCenterScreen
        )
    }

    val activeCopyrightTarget = copyrightComplaintTarget
    if (activeCopyrightTarget != null) {
        CopyrightComplaintDialog(
            initialTargetId = activeCopyrightTarget.contentId,
            initialTargetTitle = activeCopyrightTarget.contentPreview,
            initialReportedUserId = activeCopyrightTarget.reportedUserId,
            initialReportedAuthorName = activeCopyrightTarget.reportedUserName,
            defaultName = myProfile?.displayName ?: userDisplayName.orEmpty(),
            defaultEmail = userEmail.orEmpty(),
            isBusy = isBusy,
            errorMessage = copyrightComplaintError,
            onDismiss = {
                copyrightComplaintError = null
                copyrightComplaintTarget = null
            },
            onSubmit = { name, email, origDesc, targetId, targetUrlOrTitle, explanation, evidenceRef, repUid, repName, goodFaith ->
                copyrightComplaintError = null
                viewModel.submitCopyrightComplaint(
                    complainantName = name,
                    contactEmail = email,
                    originalWorkDescription = origDesc,
                    infringingTargetId = targetId,
                    infringingTargetUrlOrTitle = targetUrlOrTitle,
                    infringementExplanation = explanation,
                    evidenceReference = evidenceRef,
                    reportedUserId = repUid,
                    reportedAuthorName = repName,
                    goodFaithDeclared = goodFaith,
                    onSuccess = {
                        copyrightComplaintTarget = null
                    },
                    onError = { err ->
                        copyrightComplaintError = err
                    }
                )
            }
        )
    }

    if (pendingGoogleProfile != null && !pendingGoogleProfile.usernameConfirmed) {
        CompleteGoogleProfileDialog(
            profile = pendingGoogleProfile,
            onCheckUsernameAvailability = viewModel::checkUsernameAvailability,
            onConfirm = { name, uname, role, loc, bio, onErr ->
                viewModel.completeNewGoogleProfile(
                    displayName = name,
                    username = uname,
                    role = role,
                    location = loc,
                    bio = bio,
                    onError = onErr,
                    onSuccess = { onConsumeNewGoogleUser() }
                )
            }
        )
    }

    val activeViewerDocType = viewingLegalDocType
    if (activeViewerDocType != null) {
        val docToView = resolvedLegalDocs.byType(activeViewerDocType)
        val (accVer, accSec) = when (activeViewerDocType) {
            LegalDocType.TERMS -> currentConsentStatus?.takeIf { it.termsAccepted }?.termsVersion to currentConsentStatus?.termsAcceptedAt?.seconds
            LegalDocType.GUIDELINES -> currentConsentStatus?.takeIf { it.guidelinesAccepted }?.guidelinesVersion to currentConsentStatus?.guidelinesAcceptedAt?.seconds
            LegalDocType.PRIVACY -> currentConsentStatus?.takeIf { it.privacyAcknowledged }?.privacyVersion to currentConsentStatus?.privacyAcknowledgedAt?.seconds
        }
        LegalDocumentViewerDialog(
            document = docToView,
            docType = activeViewerDocType,
            acceptedVersion = accVer,
            acceptedAtSeconds = accSec,
            onFeedbackMessage = viewModel::notifyMessage,
            onDismiss = { viewingLegalDocType = null }
        )
    }
}

@Composable
private fun DestinationNavIcon(
    dest: TopDestination,
    selected: Boolean,
    unreadCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    val desc = stringResource(dest.labelRes)
    if (dest.route == Routes.MESSAGES && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (unreadCount > 99) "99+" else "$unreadCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = desc)
        }
    } else {
        Icon(imageVector = icon, contentDescription = desc)
    }
}
