package com.paperledger.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.BrandMark
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks

@Composable
fun LockScreen(
    onUnlock: () -> Unit,
    error: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark()
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Paper Ledger",
                style = Type.wordmark,
                color = Ledger.Ink,
                maxLines = 1,
            )
        }
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LedgerMark(
                mark = LedgerMarks.Locked,
                modifier = Modifier.size(128.dp, 84.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Locked.",
                style = Type.pageTitle,
                color = Ledger.Ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your ledger is locked. Unlock with your screen lock to see it.",
                style = Type.body,
                color = Ledger.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 280.dp),
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error,
                    style = Type.meta.copy(
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                    color = Ledger.ClayInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 280.dp),
                )
            }
            Spacer(Modifier.height(26.dp))
            PrimaryButton(
                text = "Unlock",
                onClick = onUnlock,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Nothing is shown until you unlock.",
                style = Type.caption,
                color = Ledger.Muted,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
    }
}
