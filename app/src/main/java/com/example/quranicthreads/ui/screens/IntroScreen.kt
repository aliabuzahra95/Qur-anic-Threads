package com.example.quranicthreads.ui.screens

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.R
import com.example.quranicthreads.ui.theme.DmSansFamily

private val OnboardingBg = Color(0xFF0E0E0E)
private val OnboardingSurface = Color(0xFF1E1E1E)
private val OnboardingBorder = Color(0x0FFFFFFF)
private val OnboardingInputBorder = Color(0x14FFFFFF)
private val OnboardingTextPrimary = Color(0xFFEDEDEB)
private val OnboardingTextSecondary = Color(0xFF8A8A86)
private val OnboardingTextTertiary = Color(0xFF5A5A56)
private val OnboardingAccent = Color(0xFF5080D0)

@Composable
fun IntroScreen(
    onGetStarted: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OnboardingBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Image(
                painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                contentDescription = "Qur'anic Threads logo",
                modifier = Modifier.width(100.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Qur'anic Threads",
                style = TextStyle(
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                ),
                color = OnboardingTextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Study the Qur'an with clarity",
                style = TextStyle(
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.5.sp,
                ),
                color = OnboardingTextSecondary,
            )
            Spacer(Modifier.height(44.dp))

            Column(
                modifier = Modifier.widthIn(max = 330.dp),
            ) {
                val items = listOf(
                    Icons.Outlined.Book to "Tajweed reading with word-by-word & tafsir",
                    Icons.Outlined.Description to "Folders, notes & reflections for your study",
                    Icons.Outlined.Link to "Link reflections directly to ayahs",
                    Icons.AutoMirrored.Outlined.VolumeUp to "Audio recitation with verse tracking",
                    Icons.Outlined.Refresh to "Sync your progress across devices",
                )
                items.forEachIndexed { index, (icon, label) ->
                    FeatureRow(icon = icon, label = label)
                    if (index != items.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(OnboardingBorder),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            IntroPrimaryButton(
                label = "Get Started",
                onClick = onGetStarted,
            )

            Spacer(Modifier.height(36.dp))
        }

        OnboardingPageDots(
            activeIndex = 0,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        )
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(OnboardingSurface)
                .border(1.dp, OnboardingBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OnboardingTextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
            ),
            color = OnboardingTextPrimary,
        )
    }
}

@Composable
fun IntroPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(OnboardingAccent)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp)
            .border(0.dp, Color.Transparent, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            ),
            color = Color.White,
        )
    }
}

@Composable
fun OnboardingPageDots(
    activeIndex: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(2) { index ->
            val width = animateDpAsState(targetValue = if (index == activeIndex) 20.dp else 6.dp, label = "dotWidth")
            Box(
                modifier = Modifier
                    .width(width.value)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (index == activeIndex) OnboardingAccent else OnboardingTextTertiary.copy(alpha = 0.4f),
                    ),
            )
        }
    }
}

val onboardingBackgroundColor: Color
    get() = OnboardingBg

val onboardingSurfaceColor: Color
    get() = OnboardingSurface

val onboardingBorderColor: Color
    get() = OnboardingBorder

val onboardingInputBorderColor: Color
    get() = OnboardingInputBorder

val onboardingTextPrimaryColor: Color
    get() = OnboardingTextPrimary

val onboardingTextSecondaryColor: Color
    get() = OnboardingTextSecondary

val onboardingTextTertiaryColor: Color
    get() = OnboardingTextTertiary

val onboardingAccentColor: Color
    get() = OnboardingAccent
