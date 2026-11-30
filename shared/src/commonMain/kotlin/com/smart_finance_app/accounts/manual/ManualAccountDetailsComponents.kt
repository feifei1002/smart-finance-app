package com.smart_finance_app.accounts.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource
import org.jetbrains.compose.resources.painterResource
import smart_finance_app.shared.generated.resources.Res
import smart_finance_app.shared.generated.resources.adjust
import smart_finance_app.shared.generated.resources.edit

@Composable
internal fun ManualAccountSummaryCard(account: ManualAccountResponse) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    account.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    appStringResource(account.type.labelKey) + " | " + account.currency,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
            }
            Text(
                formatManualAccountBalance(account.currentBalance, account.currency),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun ManualAccountQuickActions(
    enabled: Boolean,
    onEdit: () -> Unit,
    onAdjust: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FilledTonalButton(
            onClick = onEdit,
            enabled = enabled,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(Res.drawable.edit), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(appStringResource(StringKey.MANUAL_ACCOUNT_EDIT), textAlign = TextAlign.Center)
            }
        }
        FilledTonalButton(
            onClick = onAdjust,
            enabled = enabled,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(Res.drawable.adjust), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(appStringResource(StringKey.MANUAL_ACCOUNT_ADJUST), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun ManualAccountAdjustmentRow(
    adjustment: ManualBalanceAdjustmentResponse,
    currency: String,
    dateLabel: String
) {
    val negative = adjustment.amount.trim().startsWith("-")
    val amount = formatManualAccountBalance(adjustment.amount, currency)
    val positiveColor = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f)
        Color(0xFF7FDAC8) else Color(0xFF167C65)
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    adjustment.reason?.takeIf { it.isNotBlank() }
                        ?: appStringResource(StringKey.MANUAL_ACCOUNT_ADJUSTMENT_LABEL),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (negative) amount else "+$amount",
                modifier = Modifier.widthIn(max = 140.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                color = if (negative) MaterialTheme.colorScheme.error else positiveColor
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}