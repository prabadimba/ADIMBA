package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.local.entity.UserRole

object AdimbaRoutes {
    const val ROUTE_KASIR = "kasir"
    const val ROUTE_PRODUK = "produk"
    const val ROUTE_PELANGGAN = "pelanggan"
    const val ROUTE_RIWAYAT = "riwayat"
    const val ROUTE_PENGELUARAN = "pengeluaran"
    const val ROUTE_PEMBELIAN = "pembelian"
    const val ROUTE_LAPORAN = "laporan"
}

enum class AdimbaDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val adminOnly: Boolean = false
) {
    PELANGGAN(
        route = AdimbaRoutes.ROUTE_PELANGGAN,
        label = "Pelanggan",
        selectedIcon = Icons.Filled.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_pelanggan"
    ),
    PRODUK(
        route = AdimbaRoutes.ROUTE_PRODUK,
        label = "Produk",
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_produk"
    ),
    RIWAYAT(
        route = AdimbaRoutes.ROUTE_RIWAYAT,
        label = "Riwayat",
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_riwayat"
    ),
    KASIR(
        route = AdimbaRoutes.ROUTE_KASIR,
        label = "Kasir",
        selectedIcon = Icons.Filled.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_kasir"
    ),
    PENGELUARAN(
        route = AdimbaRoutes.ROUTE_PENGELUARAN,
        label = "Pengeluaran",
        selectedIcon = Icons.Filled.Wallet,
        unselectedIcon = Icons.Outlined.Wallet,
        testTag = "nav_pengeluaran"
    ),
    PEMBELIAN(
        route = AdimbaRoutes.ROUTE_PEMBELIAN,
        label = "Pembelian",
        selectedIcon = Icons.Filled.LocalShipping,
        unselectedIcon = Icons.Outlined.LocalShipping,
        testTag = "nav_pembelian",
        adminOnly = true
    ),
    LAPORAN(
        route = AdimbaRoutes.ROUTE_LAPORAN,
        label = "Laporan",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_laporan",
        adminOnly = true
    );

    companion object {
        fun forRole(role: UserRole): List<AdimbaDestination> {
            return when (role) {
                UserRole.ADMIN -> entries.toList()
                UserRole.KASIR -> listOf(PRODUK, RIWAYAT, KASIR, PELANGGAN, PENGELUARAN)
                UserRole.SO -> listOf(PRODUK, PEMBELIAN)
            }
        }
    }
}
