package com.frame.app.ui.support

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.frame.app.domain.support.TipOffer
import com.frame.app.ui.theme.SiyotBrown
import com.frame.app.ui.theme.SiyotCaramel
import com.frame.app.ui.theme.SiyotCream
import com.frame.app.ui.theme.SiyotEspresso
import com.frame.app.ui.theme.SiyotSand
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing
import com.frame.app.viewmodel.TipJarViewModel

/** Google Play build: tips through Google Play Billing, plus "Rate on Google Play". */
@Composable
fun TipSection() {
    val context = LocalContext.current
    val viewModel: TipJarViewModel = viewModel(factory = TipJarViewModel.Factory(context.applicationContext))
    val state by viewModel.state.collectAsStateWithLifecycle()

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
            val activity = context as? Activity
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
private fun openPlayListing(context: Context) {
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
