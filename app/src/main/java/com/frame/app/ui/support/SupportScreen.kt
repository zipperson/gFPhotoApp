package com.frame.app.ui.support

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.frame.app.R
import com.frame.app.domain.support.TipOffer
import com.frame.app.ui.theme.SiyotBrown
import com.frame.app.ui.theme.SiyotCaramel
import com.frame.app.ui.theme.SiyotCream
import com.frame.app.ui.theme.SiyotEspresso
import com.frame.app.ui.theme.SiyotSand
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing
import com.frame.app.ui.theme.SystemBarIcons
import com.frame.app.viewmodel.TipJarViewModel

/**
 * "Support Siyot": the app is free, and this page lets people leave an
 * optional tip through Google Play. Tips unlock nothing. There's also a
 * free way to help: rating the app.
 */
@Composable
fun SupportScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val viewModel: TipJarViewModel = viewModel(factory = TipJarViewModel.Factory(context.applicationContext))
    val state by viewModel.state.collectAsStateWithLifecycle()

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

            state.thankYou?.let { ThankYouCard(it) }

            when {
                state.loading && state.offers.isEmpty() -> CircularProgressIndicator(
                    color = SiyotBrown,
                    modifier = Modifier
                        .padding(vertical = Spacing.lg)
                        .size(Spacing.lg),
                )

                state.offers.isEmpty() -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Text(
                        text = "Tips aren't available right now. Check your connection and " +
                            "that Google Play is up to date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SiyotEspresso,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(
                        onClick = { viewModel.refresh() },
                        modifier = Modifier.defaultMinSize(minHeight = Sizes.touchTarget),
                    ) { Text("Try again", color = SiyotBrown) }
                }

                else -> {
                    val activity = context as? android.app.Activity
                    state.offers.forEach { offer ->
                        TipCard(offer = offer, onTip = { activity?.let { viewModel.tip(it, offer) } })
                    }
                }
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SiyotEspresso,
                    textAlign = TextAlign.Center,
                )
                LaunchedEffect(message) {
                    kotlinx.coroutines.delay(5_000)
                    viewModel.messageShown()
                }
            }

            RateButton(onClick = { openPlayListing(context) })

            Text(
                text = "Tips are paid through Google Play and don't unlock anything. " +
                    "Everything in Siyot stays free.",
                style = MaterialTheme.typography.bodySmall,
                color = SiyotEspresso.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TipCard(offer: TipOffer, onTip: () -> Unit) {
    val shape = RoundedCornerShape(Spacing.md)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SiyotSand.copy(alpha = 0.6f), shape)
            .border(BorderStroke(1.dp, SiyotCaramel.copy(alpha = 0.4f)), shape)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = offer.tip.title,
                style = MaterialTheme.typography.titleMedium,
                color = SiyotEspresso,
            )
            Text(
                text = offer.tip.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = SiyotEspresso.copy(alpha = 0.7f),
            )
        }
        Button(
            onClick = onTip,
            colors = ButtonDefaults.buttonColors(containerColor = SiyotBrown, contentColor = SiyotCream),
            modifier = Modifier.defaultMinSize(minHeight = Sizes.touchTarget),
        ) {
            Text(offer.formattedPrice, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ThankYouCard(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SiyotBrown, RoundedCornerShape(Spacing.md))
            .padding(Spacing.md)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Favorite, contentDescription = null, tint = SiyotCream)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = SiyotCream,
            modifier = Modifier.padding(start = Spacing.sm),
        )
    }
}

@Composable
private fun RateButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, SiyotBrown),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Sizes.touchTarget),
    ) {
        Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = SiyotBrown)
        Text(
            text = "Rate Siyot on Google Play",
            color = SiyotBrown,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }
}

/** Opens Siyot's Play Store page, falling back to the web page without the Play app. */
private fun openPlayListing(context: android.content.Context) {
    val pkg = context.packageName
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(market)
    } catch (_: ActivityNotFoundException) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
