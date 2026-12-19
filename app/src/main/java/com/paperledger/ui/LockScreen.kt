package com.paperledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.design.entrance

/**
 * The gate shown when App lock is on and the ledger needs the device screen lock first: paper
 * background, the wordmark, a calm "Locked." title and one InkButton. Nothing from the ledger
 * is composed behind it until the device credential succeeds.
 */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Ledger.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .padding(top = 14.dp)
                .entrance(offsetY = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text("Paper ", style = Type.wordmark, color = Ledger.Ink)
            Text(
                "Ledger",
                style = Type.wordmark.copy(fontStyle = FontStyle.Italic, color = Ledger.Accent),
            )
        }
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 34.dp)
                .entrance(offsetY = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Locked.", style = Type.pageTitle, color = Ledger.Ink)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Your ledger is waiting behind your screen lock.",
                style = Type.captionLarge.copy(textAlign = TextAlign.Center),
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(28.dp))
            InkButton(
                text = "Unlock",
                onClick = onUnlock,
                height = 52.dp,
                haptic = { select() },
                modifier = Modifier.width(200.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Use the screen lock you already trust.",
                style = Type.caption,
                color = Ledger.Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
