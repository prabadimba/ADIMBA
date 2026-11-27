package com.example.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

fun formatConciseTransactionSummary(transactionWithItems: TransactionWithItems): String {
    val firstItem = transactionWithItems.items.firstOrNull()
    val extraItemKinds = (transactionWithItems.items.size - 1).coerceAtLeast(0)
    return if (firstItem != null) {
        val base = "${firstItem.productName} (${firstItem.quantity} ${firstItem.unitName})"
        if (extraItemKinds > 0) "$base +$extraItemKinds" else base
    } else {
        "${transactionWithItems.items.sumOf { it.quantity }} item"
    }
}

@Composable
fun TransactionStatusPill(
    status: String,
    paymentMethod: String,
    modifier: Modifier = Modifier
) {
    val isVoided = status == TransactionStatus.VOIDED
    val isUnpaid = status == TransactionStatus.UNPAID
    Surface(
        color = when {
            isVoided -> MaterialTheme.colorScheme.errorContainer
            isUnpaid -> WarningAmberContainer
            else -> SuccessGreenContainer
        },
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = when {
                isVoided -> "Batal"
                isUnpaid -> "Belum Bayar"
                else -> PaymentMethods.displayLabel(paymentMethod)
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = when {
                isVoided -> MaterialTheme.colorScheme.error
                isUnpaid -> WarningAmber
                else -> SuccessGreen
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
