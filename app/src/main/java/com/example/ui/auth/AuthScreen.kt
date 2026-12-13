package com.example.ui.auth

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.AuthFormValidator
import com.example.data.model.DefaultAvatarType
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.data.repository.LiteraryRepository
import com.example.ui.components.AvatarCropperDialog
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.PhotoUploadState
import com.example.util.CropImageResult
import com.example.util.ImageCodec
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private sealed interface UsernameAvailabilityUi {
    data object Idle : UsernameAvailabilityUi
    data class Checking(val candidate: String) : UsernameAvailabilityUi
    data class Available(val candidate: String) : UsernameAvailabilityUi
    data class Unavailable(val reason: String) : UsernameAvailabilityUi
}

@Composable
fun AuthScreen(
    onAuthSuccess: (isAdminLoginAttempt: Boolean, isNewGoogleUser: Boolean) -> Unit,
    onRegistrationBusyChange: (Boolean) -> Unit = {},
    auth: FirebaseAuth = Firebase.auth,
    repository: LiteraryRepository? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val activeRepo = remember(context, repository) { repository ?: LiteraryRepository(context) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Sign In, 1 = Create Account
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    // Email Sign-In state
    var loginEmail by rememberSaveable { mutableStateOf("") }
    var loginPassword by rememberSaveable { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Forgot Password dialog state
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmail by rememberSaveable { mutableStateOf("") }
    var isSendingReset by remember { mutableStateOf(false) }

    // Registration state
    var registerName by rememberSaveable { mutableStateOf("") }
    var registerUsername by rememberSaveable { mutableStateOf("") }
    var registerEmail by rememberSaveable { mutableStateOf("") }
    var registerPassword by rememberSaveable { mutableStateOf("") }
    var registerConfirmPassword by rememberSaveable { mutableStateOf("") }
    var showRegisterPassword by remember { mutableStateOf(false) }
    var showRegisterConfirmPassword by remember { mutableStateOf(false) }
    var usernameAvailability by remember { mutableStateOf<UsernameAvailabilityUi>(UsernameAvailabilityUi.Idle) }

    var cropSourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var selectedDefaultAvatar by rememberSaveable { mutableStateOf(DefaultAvatarType.NONE) }
    val selectedPhotoPreview = remember(selectedPhotoBytes) {
        selectedPhotoBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                ImageCodec.decodeBitmapForCrop(context, uri)
            }
            when (result) {
                is CropImageResult.Success -> cropSourceBitmap = result.bitmap
                is CropImageResult.Rejected -> errorMessage = result.reason
            }
        }
    }

    // Live debounced username validation & availability check
    LaunchedEffect(selectedTab, registerUsername) {
        if (selectedTab != 1) return@LaunchedEffect
        val cleaned = UsernameValidator.normalize(registerUsername)
        if (cleaned.isBlank()) {
            usernameAvailability = UsernameAvailabilityUi.Idle
            return@LaunchedEffect
        }
        when (val local = UsernameValidator.validate(cleaned)) {
            is UsernameValidationResult.Invalid -> {
                usernameAvailability = UsernameAvailabilityUi.Unavailable(local.reason)
            }
            is UsernameValidationResult.Valid -> {
                usernameAvailability = UsernameAvailabilityUi.Checking(local.username)
                delay(320)
                val checkResult = activeRepo.checkUsernameAvailability(local.username, currentUid = null)
                usernameAvailability = checkResult.fold(
                    onSuccess = { available ->
                        if (available) {
                            UsernameAvailabilityUi.Available(local.username)
                        } else {
                            UsernameAvailabilityUi.Unavailable(
                                "Username '@${local.username}' is already taken."
                            )
                        }
                    },
                    onFailure = {
                        // Offline or pre-auth rules restriction: allow submit transaction to validate atomically
                        UsernameAvailabilityUi.Idle
                    }
                )
            }
        }
    }

    fun submitEmailSignIn() {
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        isLoading = true
        coroutineScope.launch {
            val signInResult = signInWithEmail(loginEmail, loginPassword, auth)
            signInResult.onSuccess { user ->
                val providers = user.linkedProviderIds()
                val googlePhoto = user.providerData.firstOrNull { it.providerId == "google.com" }
                    ?.photoUrl
                    ?.toString()
                    ?: if ("google.com" in providers) user.photoUrl?.toString() else null
                activeRepo.ensureAuthorProfileAndPrivateInfo(
                    displayName = user.displayName,
                    email = user.email,
                    authPhotoUrl = googlePhoto,
                    authProviders = providers,
                    emailVerified = user.isEmailVerified
                )
                isLoading = false
                onAuthSuccess(false, false)
            }.onFailure { err ->
                isLoading = false
                errorMessage = err.localizedMessage ?: "Unable to sign in."
            }
        }
    }

    fun submitEmailRegistration() {
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null

        AuthFormValidator.validateFullName(registerName)?.let {
            errorMessage = it
            return
        }
        val usernameResult = UsernameValidator.validate(registerUsername)
        if (usernameResult is UsernameValidationResult.Invalid) {
            errorMessage = usernameResult.reason
            return
        }
        val validUsername = usernameResult as UsernameValidationResult.Valid
        AuthFormValidator.validateEmail(registerEmail)?.let {
            errorMessage = it
            return
        }
        AuthFormValidator.validatePassword(registerPassword)?.let {
            errorMessage = it
            return
        }
        AuthFormValidator.validateConfirmPassword(registerPassword, registerConfirmPassword)?.let {
            errorMessage = it
            return
        }

        isLoading = true
        onRegistrationBusyChange(true)
        coroutineScope.launch {
            // Double check uniqueness before creating Firebase Auth user
            val preCheck = activeRepo.checkUsernameAvailability(validUsername.username, currentUid = null)
            if (preCheck.getOrNull() == false) {
                isLoading = false
                onRegistrationBusyChange(false)
                val takenMsg = "Username '@${validUsername.username}' is already taken. Choose another."
                usernameAvailability = UsernameAvailabilityUi.Unavailable(takenMsg)
                errorMessage = takenMsg
                return@launch
            }

            val authResult = registerWithEmail(
                email = registerEmail,
                password = registerPassword,
                fullName = registerName,
                auth = auth
            )
            authResult.onSuccess { createdUser ->
                val profileResult = activeRepo.registerAuthorProfileWithUsername(
                    fullName = registerName,
                    rawUsername = validUsername.username,
                    email = registerEmail,
                    authProviders = createdUser.linkedProviderIds().ifEmpty { listOf("password") },
                    emailVerified = createdUser.isEmailVerified,
                    defaultAvatarType = selectedDefaultAvatar,
                    optionalPhotoBytes = selectedPhotoBytes
                )
                profileResult.onSuccess {
                    selectedPhotoBytes = null
                    selectedDefaultAvatar = DefaultAvatarType.NONE
                    isLoading = false
                    onRegistrationBusyChange(false)
                    onAuthSuccess(false, false)
                }.onFailure { profileErr ->
                    // Prevent orphaned Auth account if atomic username registration failed
                    runCatching { createdUser.delete().await() }
                    runCatching { auth.signOut() }
                    isLoading = false
                    onRegistrationBusyChange(false)
                    errorMessage = profileErr.localizedMessage
                        ?: "Could not reserve username or create profile. Please try again."
                }
            }.onFailure { err ->
                isLoading = false
                onRegistrationBusyChange(false)
                errorMessage = err.localizedMessage ?: "Account creation failed."
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Literary Masthead Emblem
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ODIA LITERARY COMMUNITY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        letterSpacing = 1.1.sp
                    )
                }
            }

            Text(
                text = stringResource(R.string.app_name_odia),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = OdiaDisplayFontFamily,
                    fontSize = 32.sp,
                    lineHeight = 44.sp
                ),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.tagline_odia),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = OdiaFontFamily,
                    lineHeight = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            // Editorial Hero Artwork Card
            Card(
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box {
                    Image(
                        painter = painterResource(id = R.drawable.img_editorial_hero),
                        contentDescription = "Odia palm-leaf manuscripts and literary journal",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.56f),
                        shape = RoundedCornerShape(topEnd = 12.dp),
                        modifier = Modifier.align(Alignment.BottomStart)
                    ) {
                        Text(
                            text = "Poetry • Stories • Articles • Reflections",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("auth_error_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (infoMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("auth_info_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = infoMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Main Authentication Card (Sign In / Create Account)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                if (!isLoading) {
                                    selectedTab = 0
                                    errorMessage = null
                                    infoMessage = null
                                }
                            },
                            text = { Text("Sign In", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("auth_tab_sign_in")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                if (!isLoading) {
                                    selectedTab = 1
                                    errorMessage = null
                                    infoMessage = null
                                }
                            },
                            text = { Text("Create Account", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("auth_tab_register")
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        if (selectedTab == 0) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess(false, false)
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorMessage = msg
                                        },
                                        scope = coroutineScope,
                                        onAuthCancelled = {
                                            isLoading = false
                                        },
                                        onAuthResult = { isNew ->
                                            isLoading = false
                                            onAuthSuccess(false, isNew)
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.sign_in_google),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f))
                                Text(
                                    text = "OR SIGN IN WITH EMAIL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f))
                            }

                            OutlinedTextField(
                                value = loginEmail,
                                onValueChange = { loginEmail = it },
                                label = { Text("Email Address") },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null)
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_login_email_input")
                            )

                            OutlinedTextField(
                                value = loginPassword,
                                onValueChange = { loginPassword = it },
                                label = { Text("Password") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showLoginPassword = !showLoginPassword },
                                        modifier = Modifier.testTag("auth_login_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (showLoginPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showLoginPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (showLoginPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitEmailSignIn() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_login_password_input")
                            )

                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = {
                                        resetEmail = loginEmail.trim()
                                        showForgotPasswordDialog = true
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.testTag("auth_forgot_password_button")
                                ) {
                                    Text("Forgot Password?")
                                }
                            }

                            OutlinedButton(
                                onClick = { submitEmailSignIn() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("auth_email_sign_in_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Signing in...", style = MaterialTheme.typography.labelLarge)
                                } else {
                                    Text("Sign In with Email", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        } else {
                            // Registration Form
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                                        .clickable(enabled = !isLoading) {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("auth_register_photo_picker")
                                ) {
                                    when {
                                        selectedPhotoPreview != null -> {
                                            Image(
                                                bitmap = selectedPhotoPreview,
                                                contentDescription = "Selected profile picture preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        selectedDefaultAvatar == DefaultAvatarType.MALE -> {
                                            Image(
                                                painter = painterResource(id = R.drawable.avatar_default_male),
                                                contentDescription = "Built-in male default avatar preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        selectedDefaultAvatar == DefaultAvatarType.FEMALE -> {
                                            Image(
                                                painter = painterResource(id = R.drawable.avatar_default_female),
                                                contentDescription = "Built-in female default avatar preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.Default.AddAPhoto,
                                                contentDescription = "Add optional profile photo",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Profile Picture (Optional)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = when {
                                            selectedPhotoBytes != null -> "Custom portrait ready to upload"
                                            selectedDefaultAvatar == DefaultAvatarType.MALE -> "Using built-in Male default avatar"
                                            selectedDefaultAvatar == DefaultAvatarType.FEMALE -> "Using built-in Female default avatar"
                                            else -> "Optional: pick a default avatar or upload a portrait"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selectedPhotoBytes != null) {
                                    IconButton(
                                        onClick = { selectedPhotoBytes = null },
                                        enabled = !isLoading,
                                        modifier = Modifier.testTag("auth_register_photo_remove")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Remove selected profile photo",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = selectedDefaultAvatar == DefaultAvatarType.MALE,
                                    onClick = {
                                        selectedDefaultAvatar = DefaultAvatarType.MALE
                                        selectedPhotoBytes = null
                                    },
                                    enabled = !isLoading,
                                    leadingIcon = {
                                        Image(
                                            painter = painterResource(id = R.drawable.avatar_default_male),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                        )
                                    },
                                    label = { Text("Male", maxLines = 1) },
                                    modifier = Modifier.testTag("auth_default_avatar_male")
                                )
                                FilterChip(
                                    selected = selectedDefaultAvatar == DefaultAvatarType.FEMALE,
                                    onClick = {
                                        selectedDefaultAvatar = DefaultAvatarType.FEMALE
                                        selectedPhotoBytes = null
                                    },
                                    enabled = !isLoading,
                                    leadingIcon = {
                                        Image(
                                            painter = painterResource(id = R.drawable.avatar_default_female),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                        )
                                    },
                                    label = { Text("Female", maxLines = 1) },
                                    modifier = Modifier.testTag("auth_default_avatar_female")
                                )
                                FilterChip(
                                    selected = selectedDefaultAvatar == DefaultAvatarType.NONE && selectedPhotoBytes == null,
                                    onClick = {
                                        selectedDefaultAvatar = DefaultAvatarType.NONE
                                        selectedPhotoBytes = null
                                    },
                                    enabled = !isLoading,
                                    label = { Text("Initials", maxLines = 1) },
                                    modifier = Modifier.testTag("auth_default_avatar_none")
                                )
                            }

                            OutlinedTextField(
                                value = registerName,
                                onValueChange = { registerName = it.take(60) },
                                label = { Text("Full Name *") },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null)
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_register_name_input")
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedTextField(
                                    value = registerUsername,
                                    onValueChange = { raw ->
                                        registerUsername = raw.removePrefix("@").take(UsernameValidator.MAX_LENGTH)
                                    },
                                    label = { Text("Unique Username *") },
                                    placeholder = { Text("e.g., sarala_poet") },
                                    leadingIcon = {
                                        Icon(Icons.Default.AlternateEmail, contentDescription = null)
                                    },
                                    singleLine = true,
                                    enabled = !isLoading,
                                    isError = usernameAvailability is UsernameAvailabilityUi.Unavailable,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_register_username_input")
                                )
                                when (val status = usernameAvailability) {
                                    UsernameAvailabilityUi.Idle -> {
                                        Text(
                                            text = "3–30 characters: English letters, numbers, underscores (_). Case-insensitive unique.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    is UsernameAvailabilityUi.Checking -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.testTag("auth_register_username_status")
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 1.5.dp, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = "Checking @${status.candidate}...",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    is UsernameAvailabilityUi.Available -> {
                                        Text(
                                            text = "@${status.candidate} is available",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("auth_register_username_status")
                                        )
                                    }
                                    is UsernameAvailabilityUi.Unavailable -> {
                                        Text(
                                            text = status.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("auth_register_username_status")
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = registerEmail,
                                onValueChange = { registerEmail = it.take(160) },
                                label = { Text("Email Address *") },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null)
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_register_email_input")
                            )

                            OutlinedTextField(
                                value = registerPassword,
                                onValueChange = { registerPassword = it.take(128) },
                                label = { Text("Password *") },
                                supportingText = {
                                    Text("At least 8 characters with letters and numbers")
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showRegisterPassword = !showRegisterPassword },
                                        modifier = Modifier.testTag("auth_register_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (showRegisterPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showRegisterPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (showRegisterPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_register_password_input")
                            )

                            OutlinedTextField(
                                value = registerConfirmPassword,
                                onValueChange = { registerConfirmPassword = it.take(128) },
                                label = { Text("Confirm Password *") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showRegisterConfirmPassword = !showRegisterConfirmPassword },
                                        modifier = Modifier.testTag("auth_register_confirm_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (showRegisterConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showRegisterConfirmPassword) "Hide confirm password" else "Show confirm password"
                                        )
                                    }
                                },
                                visualTransformation = if (showRegisterConfirmPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitEmailRegistration() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_register_confirm_password_input")
                            )

                            Button(
                                onClick = { submitEmailRegistration() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("auth_register_submit_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Creating Account...", style = MaterialTheme.typography.labelLarge)
                                } else {
                                    Text("Create Author Account", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Dedicated Editorial Admin Login Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Editorial Admin Portal",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Sign in with an authorized Editorial Admin Google account to access moderation reports, post governance, and community roles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess(true, false)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = coroutineScope,
                                onAuthCancelled = {
                                    isLoading = false
                                },
                                onAuthResult = { isNew ->
                                    isLoading = false
                                    onAuthSuccess(true, isNew)
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_google_sign_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Admin Login with Google",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Literary Charter Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CharterRow(
                        icon = Icons.Default.EditNote,
                        title = "Publish in Odia & English",
                        subtitle = "Share original poetry, short stories, articles, and thoughts with preserved Odia script."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CharterRow(
                        icon = Icons.Default.Groups,
                        title = "Connect with Literary Voices",
                        subtitle = "Follow poets, storytellers, educators, and emerging writers across Odisha and beyond."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CharterRow(
                        icon = Icons.Default.VerifiedUser,
                        title = "Distraction-Free Reading Sanctuary",
                        subtitle = "Zero reels, zero videos, zero animated GIFs. Pure literature and respectful discussion."
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.literary_charter_short),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSendingReset) showForgotPasswordDialog = false },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your registered email address and we will send a password reset link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it.take(160) },
                        label = { Text("Email Address") },
                        singleLine = true,
                        enabled = !isSendingReset,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_reset_email_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSendingReset = true
                        coroutineScope.launch {
                            val result = sendPasswordReset(resetEmail, auth)
                            isSendingReset = false
                            showForgotPasswordDialog = false
                            result.onSuccess {
                                errorMessage = null
                                infoMessage = "Password reset link sent to ${resetEmail.trim()} (if an account exists)."
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Failed to send password reset email."
                            }
                        }
                    },
                    enabled = !isSendingReset && resetEmail.isNotBlank(),
                    modifier = Modifier.testTag("auth_send_reset_button")
                ) {
                    if (isSendingReset) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Send Reset Link")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showForgotPasswordDialog = false },
                    enabled = !isSendingReset
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (cropSourceBitmap != null) {
        AvatarCropperDialog(
            sourceBitmap = cropSourceBitmap!!,
            photoUploadState = PhotoUploadState.Idle,
            onDismiss = {
                cropSourceBitmap?.recycle()
                cropSourceBitmap = null
            },
            onConfirmCrop = { jpegBytes ->
                selectedPhotoBytes = jpegBytes
                cropSourceBitmap?.recycle()
                cropSourceBitmap = null
            }
        )
    }
}

@Composable
private fun CharterRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
