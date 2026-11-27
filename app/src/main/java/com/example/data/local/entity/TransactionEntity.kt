package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

object TransactionStatus {
    const val COMPLETED = "COMPLETED"
    const val VOIDED = "VOIDED"
    const val UNPAID = "BELUM_BAYAR"

    fun labelOf(status: String): String = when (status) {
        UNPAID -> "Belum Bayar"
        VOIDED -> "Dibatalkan"
        else -> "Lunas"
    }
}

object PaymentMethods {
    const val TUNAI = "TUNAI"
    const val QRIS = "QRIS"
    const val E_WALLET = "EWALLET"
    const val TRANSFER = "TRANSFER"
    const val KASBON = "KASBON"

    val all = listOf(TUNAI, QRIS, E_WALLET, TRANSFER, KASBON)

    fun displayLabel(method: String): String = when (method.uppercase()) {
        TUNAI -> "Tunai"
        QRIS -> "QRIS"
        E_WALLET, "E-WALLET" -> "e-Wallet"
        TRANSFER -> "Transfer"
        KASBON -> "Kasbon"
        "DEBIT" -> "Debit"
        else -> method
    }
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val receiptNumber: String,
    val createdAt: Long = System.currentTimeMillis(),
    val subtotal: Long,
    val discountAmount: Long = 0L,
    val totalAmount: Long,
    val paymentMethod: String,
    val cashReceived: Long,
    val changeAmount: Long,
    val customerId: Long? = null,
    val customerName: String = "Pelanggan Umum",
    val cashierName: String = "",
    val notes: String = "",
    val status: String = TransactionStatus.COMPLETED
) {
    fun isCustomerKasbon(): Boolean =
        status == TransactionStatus.UNPAID || paymentMethod == PaymentMethods.KASBON
}
