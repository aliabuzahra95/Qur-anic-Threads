package com.example.quranicthreads

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.quranicthreads.data.model.ThemePreference
import com.example.quranicthreads.data.settings.ThemePreferenceStore
import com.example.quranicthreads.data.supabase.SupabaseAuthRepository
import com.example.quranicthreads.data.supabase.SupabaseSessionStore
import com.example.quranicthreads.navigation.AppNavigation
import com.example.quranicthreads.ui.screens.AuthMode
import com.example.quranicthreads.ui.screens.AuthInputField
import com.example.quranicthreads.ui.screens.AuthScreen
import com.example.quranicthreads.ui.screens.IntroScreen
import com.example.quranicthreads.ui.screens.IntroPrimaryButton
import com.example.quranicthreads.ui.screens.onboardingBackgroundColor
import com.example.quranicthreads.ui.screens.onboardingTextPrimaryColor
import com.example.quranicthreads.ui.screens.onboardingTextSecondaryColor
import com.example.quranicthreads.ui.theme.AppTheme
import com.example.quranicthreads.ui.theme.DmSansFamily
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private var incomingDeepLinkUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingDeepLinkUrl = intent?.dataString
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val coroutineScope = rememberCoroutineScope()
            val themePreferenceStore = remember(context) { ThemePreferenceStore(context) }
            val sharedPreferences = remember(context) {
                context.getSharedPreferences(ONBOARDING_PREFS, Context.MODE_PRIVATE)
            }
            val supabaseSessionStore = remember(context) { SupabaseSessionStore(context) }
            val supabaseAuthRepository = remember(supabaseSessionStore) {
                SupabaseAuthRepository(supabaseSessionStore)
            }
            val selectedTheme by themePreferenceStore.selectedTheme.collectAsState(initial = ThemePreference.DEEP_OCEAN)
            var hasOnboarded by remember {
                mutableStateOf(sharedPreferences.getBoolean(HAS_ONBOARDED_KEY, false))
            }
            var onboardingStep by rememberSaveable(hasOnboarded) {
                mutableStateOf(if (hasOnboarded) OnboardingStep.APP else OnboardingStep.INTRO)
            }
            var showAuthOverlay by rememberSaveable { mutableStateOf(false) }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { }

            LaunchedEffect(Unit) {
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            var authBanner by remember { mutableStateOf<AuthBannerMessage?>(null) }
            var passwordRecoveryState by rememberSaveable { mutableStateOf<PasswordRecoveryUiState?>(null) }

            LaunchedEffect(incomingDeepLinkUrl) {
                val callbackUrl = incomingDeepLinkUrl ?: return@LaunchedEffect
                if (!callbackUrl.contains("type=recovery", ignoreCase = true)) return@LaunchedEffect
                passwordRecoveryState = PasswordRecoveryUiState(
                    stage = PasswordRecoveryStage.COMPLETING_LINK,
                    message = "Completing your password reset link...",
                )
                supabaseAuthRepository.completePasswordRecovery(callbackUrl)
                    .onSuccess {
                        passwordRecoveryState = PasswordRecoveryUiState(
                            stage = PasswordRecoveryStage.ENTER_NEW_PASSWORD,
                            message = null,
                        )
                    }
                    .onFailure { error ->
                        passwordRecoveryState = PasswordRecoveryUiState(
                            stage = PasswordRecoveryStage.ERROR,
                            message = error.message ?: "This password reset link could not be completed.",
                        )
                    }
                incomingDeepLinkUrl = null
            }

            AppTheme(themePreference = selectedTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        !hasOnboarded && onboardingStep == OnboardingStep.INTRO -> {
                            IntroScreen(
                                onGetStarted = { onboardingStep = OnboardingStep.AUTH },
                            )
                        }

                        !hasOnboarded && onboardingStep == OnboardingStep.AUTH -> {
                            AuthFlowScreen(
                                repository = supabaseAuthRepository,
                                onBack = { onboardingStep = OnboardingStep.INTRO },
                                externalBanner = authBanner,
                                onClearExternalBanner = { authBanner = null },
                                onAuthenticated = {
                                    sharedPreferences.edit().putBoolean(HAS_ONBOARDED_KEY, true).apply()
                                    hasOnboarded = true
                                    onboardingStep = OnboardingStep.APP
                                    authBanner = null
                                },
                            )
                        }

                        else -> {
                            AppNavigation(
                                selectedTheme = selectedTheme,
                                onToggleTheme = {
                                    coroutineScope.launch { themePreferenceStore.toggleLightDark() }
                                },
                                onSelectTheme = { theme ->
                                    coroutineScope.launch { themePreferenceStore.setTheme(theme) }
                                },
                                onOpenAuthScreen = {
                                    showAuthOverlay = true
                                },
                            )

                            if (showAuthOverlay) {
                                AuthFlowScreen(
                                    repository = supabaseAuthRepository,
                                    onBack = { showAuthOverlay = false },
                                    externalBanner = authBanner,
                                    onClearExternalBanner = { authBanner = null },
                                    onAuthenticated = {
                                        sharedPreferences.edit().putBoolean(HAS_ONBOARDED_KEY, true).apply()
                                        hasOnboarded = true
                                        showAuthOverlay = false
                                        authBanner = null
                                    },
                                )
                            }
                        }
                    }

                    passwordRecoveryState?.let { recoveryState ->
                        PasswordRecoveryDialog(
                            state = recoveryState,
                            onDismiss = { passwordRecoveryState = null },
                            onSubmit = { newPassword ->
                                coroutineScope.launch {
                                    passwordRecoveryState = PasswordRecoveryUiState(
                                        stage = PasswordRecoveryStage.SUBMITTING,
                                        message = "Saving your new password...",
                                    )
                                    supabaseAuthRepository.updatePassword(newPassword)
                                        .onSuccess {
                                            passwordRecoveryState = PasswordRecoveryUiState(
                                                stage = PasswordRecoveryStage.SUCCESS,
                                                message = "Your password has been updated. You can keep using the app with your new password.",
                                            )
                                        }
                                        .onFailure { error ->
                                            passwordRecoveryState = PasswordRecoveryUiState(
                                                stage = PasswordRecoveryStage.ERROR,
                                                message = error.message ?: "We couldn't update your password. Please try the email link again.",
                                            )
                                        }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingDeepLinkUrl = intent.dataString
    }

    companion object {
        private const val ONBOARDING_PREFS = "onboarding_preferences"
        private const val HAS_ONBOARDED_KEY = "has_onboarded"
    }

}

private enum class OnboardingStep {
    INTRO,
    AUTH,
    APP,
}

@Composable
private fun AuthFlowScreen(
    repository: SupabaseAuthRepository,
    onBack: () -> Unit,
    externalBanner: AuthBannerMessage?,
    onClearExternalBanner: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(AuthMode.LOGIN) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var statusIsError by rememberSaveable { mutableStateOf(false) }
    var isBusy by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(externalBanner?.nonce) {
        val banner = externalBanner ?: return@LaunchedEffect
        statusMessage = banner.message
        statusIsError = banner.isError
    }

    AuthScreen(
        mode = mode,
        email = email,
        password = password,
        isBusy = isBusy,
        statusMessage = statusMessage,
        statusIsError = statusIsError,
        onBack = onBack,
        onEmailChanged = {
            email = it
            statusMessage = null
            onClearExternalBanner()
        },
        onPasswordChanged = {
            password = it
            statusMessage = null
            onClearExternalBanner()
        },
        onForgotPassword = {
            if (isBusy) return@AuthScreen
            if (email.isBlank()) {
                statusIsError = true
                statusMessage = "Enter your email first, then tap Forgot password so we know where to send the reset link."
                onClearExternalBanner()
                return@AuthScreen
            }

            coroutineScope.launch {
                isBusy = true
                onClearExternalBanner()
                repository.requestPasswordReset(email)
                    .onSuccess {
                        statusIsError = false
                        statusMessage = "Password reset email sent. Open the link in that email to choose a new password."
                    }
                    .onFailure { error ->
                        statusIsError = true
                        statusMessage = error.message ?: "We couldn't send the password reset email."
                    }
                isBusy = false
            }
        },
        onSubmit = {
            if (isBusy) return@AuthScreen
            if (email.isBlank() || password.isBlank()) {
                statusIsError = true
                statusMessage = "Email and password are both required."
                return@AuthScreen
            }

            coroutineScope.launch {
                isBusy = true
                onClearExternalBanner()
                val result = if (mode == AuthMode.LOGIN) {
                    repository.signIn(email, password)
                } else {
                    repository.signUp(email, password)
                }
                isBusy = false
                result.onSuccess { session ->
                    password = ""
                    if (session == null) {
                        statusIsError = false
                        statusMessage = "Account created. Please check your email and confirm it before signing in."
                    } else {
                        statusMessage = null
                        onAuthenticated()
                    }
                }.onFailure { error ->
                    statusIsError = true
                    statusMessage = error.message ?: "Something went wrong while signing in."
                }
            }
        },
        onToggleMode = {
            mode = if (mode == AuthMode.LOGIN) AuthMode.SIGNUP else AuthMode.LOGIN
            statusMessage = null
            onClearExternalBanner()
        },
    )
}

private data class AuthBannerMessage(
    val message: String,
    val isError: Boolean,
    val nonce: Long,
)

private enum class PasswordRecoveryStage {
    COMPLETING_LINK,
    ENTER_NEW_PASSWORD,
    SUBMITTING,
    SUCCESS,
    ERROR,
}

private data class PasswordRecoveryUiState(
    val stage: PasswordRecoveryStage,
    val message: String?,
)

@Composable
private fun PasswordRecoveryDialog(
    state: PasswordRecoveryUiState,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val isEntryStage = state.stage == PasswordRecoveryStage.ENTER_NEW_PASSWORD
    val isBusy = state.stage == PasswordRecoveryStage.COMPLETING_LINK || state.stage == PasswordRecoveryStage.SUBMITTING

    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(onboardingBackgroundColor, RoundedCornerShape(24.dp))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(24.dp))
                .padding(24.dp),
        ) {
            Column {
                Text(
                    text = "Reset Password",
                    style = TextStyle(
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    ),
                    color = onboardingTextPrimaryColor,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when (state.stage) {
                        PasswordRecoveryStage.COMPLETING_LINK ->
                            "We're validating your reset link now."
                        PasswordRecoveryStage.ENTER_NEW_PASSWORD ->
                            "Choose your new password below."
                        PasswordRecoveryStage.SUBMITTING ->
                            "We're saving your new password."
                        PasswordRecoveryStage.SUCCESS ->
                            "Your password has been updated successfully."
                        PasswordRecoveryStage.ERROR ->
                            "We couldn't complete the password reset."
                    },
                    style = TextStyle(
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                    ),
                    color = onboardingTextSecondaryColor,
                )

                state.message?.let { message ->
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = message,
                        style = TextStyle(
                            fontFamily = DmSansFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                        ),
                        color = if (state.stage == PasswordRecoveryStage.ERROR) Color(0xFFFFB0B0) else onboardingTextPrimaryColor,
                    )
                }

                if (isEntryStage) {
                    Spacer(Modifier.height(20.dp))
                    AuthInputField(
                        value = newPassword,
                        placeholder = "New password",
                        onValueChange = {
                            newPassword = it
                            localError = null
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Spacer(Modifier.height(14.dp))
                    AuthInputField(
                        value = confirmPassword,
                        placeholder = "Confirm new password",
                        onValueChange = {
                            confirmPassword = it
                            localError = null
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        visualTransformation = PasswordVisualTransformation(),
                    )

                    localError?.let { message ->
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = message,
                            style = TextStyle(
                                fontFamily = DmSansFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.sp,
                            ),
                            color = Color(0xFFFFB0B0),
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                if (isEntryStage) {
                    IntroPrimaryButton(
                        label = "Save New Password",
                        onClick = {
                            when {
                                newPassword.length < 6 -> {
                                    localError = "Use at least 6 characters for the new password."
                                }
                                newPassword != confirmPassword -> {
                                    localError = "The two password fields don't match yet."
                                }
                                else -> onSubmit(newPassword)
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Cancel",
                        style = TextStyle(
                            fontFamily = DmSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        ),
                        color = onboardingTextSecondaryColor,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(8.dp)
                            .clickable(onClick = onDismiss),
                    )
                } else if (!isBusy) {
                    IntroPrimaryButton(
                        label = "Close",
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}
