package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class ProductWithUnits(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "productId"
    )
    val rawUnits: List<ProductUnitEntity>
) {
    val units: List<ProductUnitEntity>
        get() = rawUnits
            .sortedBy { it.sortOrder }
            .ifEmpty {
                listOf(
                    ProductUnitEntity(
                        id = -product.id,
                        productId = product.id,
                        unitName = "Pcs",
                        price = product.price,
                        conversionFactor = 1,
                        sortOrder = 0
                    )
                )
            }

    val defaultUnit: ProductUnitEntity
        get() = units.first()
}
