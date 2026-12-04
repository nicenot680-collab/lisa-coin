package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "SavedFinds")
data class SavedFindEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val denomination: String,
    val seriesName: String,
    val year: String,
    val mintMark: String,
    val matchedSpecId: Int?,
    val hasPotentialError: Boolean,
    val aboveFaceValue: Boolean,
    val estimatedValueRange: String,
    val confidenceScore: Int,
    val identifiedErrorsJson: String,
    val damageVsMintErrorAnalysis: String,
    val silverOrMetalNote: String,
    val loupeChecklistJson: String,
    val summary: String,
    val obverseImagePath: String?,
    val reverseImagePath: String?,
    val userNotes: String = "",
    val isHighInterest: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
