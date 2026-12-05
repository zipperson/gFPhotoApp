package com.frame.app.ui.camera

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.frame.app.domain.credits.CreditBalance
import com.frame.app.domain.credits.CreditPlan
import com.frame.app.domain.credits.FREE_CREDITS
import com.frame.app.platform.billing.PlanOffer
import com.frame.app.ui.theme.SiyotBrown
import com.frame.app.ui.theme.SiyotCream
import com.frame.app.ui.theme.SiyotEspresso
import com.frame.app.ui.theme.SiyotSand
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * The plans sheet: the user's balance, then the four credit plans with the
 * price Google Play will charge. Subscribing is Google Play's own purchase
 * sheet; this screen never handles payment details.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansSheet(
    balance: CreditBalance?,
    offers: List<PlanOffer>,
    loading: Boolean,
    busy: Boolean,
    onSubscribe: (PlanOffer) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SiyotBrown)
                Text(
                    text = "AI credits",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = Spacing.xs),
                )
            }

            Text(
                text = balanceLine(balance),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "Each AI tip uses 1 credit. New users get $FREE_CREDITS free credits. " +
                    "The on-screen guides are always free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )

            when {
                loading && offers.isEmpty() -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.lg),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = SiyotBrown, modifier = Modifier.size(Spacing.lg))
                }

                offers.isEmpty() -> Column(
                    modifier = Modifier.padding(vertical = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Text(
                        text = "Plans aren't available right now. Check your connection and that " +
                            "Google Play is up to date.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.defaultMinSize(minHeight = Sizes.touchTarget),
                    ) { Text("Try again") }
                }

                else -> offers.forEach { offer ->
                    PlanCard(
                        offer = offer,
                        isCurrent = balance?.plan == offer.plan,
                        enabled = !busy,
                        onClick = { onSubscribe(offer) },
                    )
                }
            }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = SiyotBrown,
                        modifier = Modifier.size(Spacing.md),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Adding your credits",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = Spacing.xs),
                    )
                }
            }

            Text(
                text = "Plans renew every month until you cancel in Google Play. Credits reset " +
                    "each month and unused credits don't roll over. Upgrades start right away; " +
                    "downgrades start at your next renewal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
    }
}

@Composable
private fun PlanCard(
    offer: PlanOffer,
    isCurrent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val plan = offer.plan
    val shape = RoundedCornerShape(Spacing.md)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                if (isCurrent) BorderStroke(2.dp, SiyotBrown)
                else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
                shape,
            )
            .clickable(enabled = enabled && !isCurrent, role = Role.Button, onClick = onClick)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plan.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${plan.credits} credits a month",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "About ₱${String.format(Locale.US, "%.2f", plan.pesosPerCredit)} per credit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        if (isCurrent) {
            Text(
                text = "Current plan",
                style = MaterialTheme.typography.labelLarge,
                color = SiyotBrown,
            )
        } else {
            Button(
                onClick = onClick,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiyotBrown,
                    contentColor = SiyotCream,
                ),
                modifier = Modifier.defaultMinSize(minHeight = Sizes.touchTarget),
            ) {
                Text("${offer.formattedPrice} / mo")
            }
        }
    }
}

private fun balanceLine(balance: CreditBalance?): String {
    if (balance == null) return "Checking your balance"
    val base = "${balance.total} credits left"
    val ends = balance.subscriptionEndsAtMs
    return if (balance.subscription > 0 && ends != null) {
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ends))
        "$base. Plan credits renew on $date"
    } else base
}
