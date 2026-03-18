package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.ui.theme.DmSansFamily

enum class AuthMode {
    LOGIN,
    SIGNUP,
}

@Composable
fun AuthScreen(
    mode: AuthMode,
    email: String,
    password: String,
    isBusy: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    onBack: () -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    onToggleMode: () -> Unit,
) {
    val blockerInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(onboardingBackgroundColor),
        contentAlignment = Alignment.TopStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = blockerInteraction,
                    indication = null,
                    onClick = {},
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .padding(top = 48.dp)
                    .clickable(onClick = onBack),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.ArrowBackIosNew,
                    contentDescription = "Back",
                    tint = onboardingTextSecondaryColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Back",
                    style = TextStyle(
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                    ),
                    color = onboardingTextSecondaryColor,
                )
            }

            Spacer(Modifier.height(36.dp))

            Text(
                text = if (mode == AuthMode.LOGIN) "Welcome back" else "Create account",
                style = TextStyle(
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                ),
                color = onboardingTextPrimaryColor,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (mode == AuthMode.LOGIN) {
                    "Sign in to continue your journey"
                } else {
                    "Start your Qur'anic study journey"
                },
                style = TextStyle(
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                ),
                color = onboardingTextSecondaryColor,
            )
            Spacer(Modifier.height(32.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AuthInputField(
                    value = email,
                    placeholder = "Email",
                    onValueChange = onEmailChanged,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                )
                AuthInputField(
                    value = password,
                    placeholder = "Password",
                    onValueChange = onPasswordChanged,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    visualTransformation = PasswordVisualTransformation(),
                )
            }

            if (mode == AuthMode.LOGIN) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "Forgot password?",
                        style = TextStyle(
                            fontFamily = DmSansFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.5.sp,
                        ),
                        color = onboardingTextTertiaryColor,
                        modifier = Modifier.clickable(onClick = onForgotPassword),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            IntroPrimaryButton(
                label = if (isBusy) {
                    if (mode == AuthMode.LOGIN) "Signing in..." else "Creating account..."
                } else {
                    if (mode == AuthMode.LOGIN) "Sign in" else "Create account"
                },
                onClick = onSubmit,
            )

            statusMessage?.let { message ->
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (statusIsError) Color(0x20D97070) else Color(0x145080D0))
                        .border(
                            1.dp,
                            if (statusIsError) Color(0x40D97070) else Color(0x335080D0),
                            RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = message,
                        style = TextStyle(
                            fontFamily = DmSansFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                        ),
                        color = if (statusIsError) Color(0xFFFFB0B0) else onboardingTextPrimaryColor,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (mode == AuthMode.LOGIN) {
                        "Don't have an account? "
                    } else {
                        "Already have an account? "
                    },
                    style = TextStyle(
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.5.sp,
                    ),
                    color = onboardingTextTertiaryColor,
                )
                Text(
                    text = if (mode == AuthMode.LOGIN) "Create one" else "Sign in",
                    style = TextStyle(
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                    ),
                    color = Color(0xFF6D96DE),
                    modifier = Modifier.clickable(onClick = onToggleMode),
                )
            }

            Spacer(Modifier.height(36.dp))
        }

        OnboardingPageDots(
            activeIndex = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        )
    }
}

@Composable
fun AuthInputField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    var isFocused by remember { mutableStateOf(false) }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1A1A))
            .border(
                1.dp,
                if (isFocused) Color(0x4D5080D0) else onboardingInputBorderColor,
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 15.dp, vertical = 15.dp)
            .onFocusChanged { isFocused = it.isFocused },
        textStyle = TextStyle(
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.5.sp,
            color = onboardingTextPrimaryColor,
        ),
        keyboardOptions = keyboardOptions,
        singleLine = true,
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(onboardingAccentColor),
        decorationBox = { innerTextField ->
            if (value.isBlank()) {
                Text(
                    text = placeholder,
                    style = TextStyle(
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.5.sp,
                    ),
                    color = onboardingTextTertiaryColor,
                )
            }
            innerTextField()
        },
    )
}
