package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.components.AppCard
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors

@Composable
fun ThreadDetailScreen(
    threadIndex: Int,
    onBack: () -> Unit,
) {
    val C = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(C.bg),
    ) {
        StandardTopBar(title = "Threads")

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 15.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            AppCard(accentColor = C.accentBar) {
                Text(
                    text = "This older thread detail view has been retired. The new Threads experience now opens focused discovery sheets directly from the Threads dashboard.",
                    style = AppType.bodyText,
                    color = C.textBody,
                    lineHeight = AppType.bodyText.fontSize * 1.55f,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Thread reference: #${threadIndex + 1}",
                    style = AppType.secondaryText,
                    color = C.textSecondary,
                )
            }
        }
    }
}
