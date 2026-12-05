package com.frame.app.ui.support

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frame.app.R
import com.frame.app.ui.theme.SiyotCream
import com.frame.app.ui.theme.SiyotEspresso
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing
import com.frame.app.ui.theme.SystemBarIcons

/**
 * "Support Siyot": the app is free, and this page lets people leave an
 * optional tip. Tips unlock nothing.
 *
 * How a tip is paid depends on where the app came from, so [TipSection] has one
 * implementation per build flavor: Google Play Billing in `src/play`, a
 * bank-transfer QR code in `src/github` (Play doesn't allow other payment
 * methods in apps it distributes).
 */
@Composable
fun SupportScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    SystemBarIcons(darkIcons = true)
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SiyotCream)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(Sizes.touchTarget)
                    .clickable(role = Role.Button, onClickLabel = "Back to camera", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = SiyotEspresso,
                )
            }
            Text(
                text = "Support Siyot",
                style = MaterialTheme.typography.titleLarge,
                color = SiyotEspresso,
                modifier = Modifier.padding(start = Spacing.xs),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(128.dp),
            )
            Text(
                text = "Siyot is free, with no ads and no subscriptions.",
                style = MaterialTheme.typography.titleMedium,
                color = SiyotEspresso,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "If it helped you take a better photo, you can leave a tip. " +
                    "It's entirely optional and keeps the app growing.",
                style = MaterialTheme.typography.bodyMedium,
                color = SiyotEspresso.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )

            TipSection()
        }
    }
}
