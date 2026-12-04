package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "coin_specifications")
data class CoinSpecificationEntity(
    @PrimaryKey val id: Int,
    val denomination: String,
    val denominationNormalized: String,
    val seriesName: String,
    val composition: String,
    val silverContentPercent: Double,
    val weightGrams: Double,
    val diameterMm: Double,
    val edgeType: String,
    val mintYearsStart: Int,
    val mintYearsEnd: Int,
    val yearsDisplay: String,
    val notableMintMarks: String,
    val keyErrorsAndVarieties: String,
    val faceValueCents: Int
)
