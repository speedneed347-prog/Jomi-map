package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "land_calculations")
data class LandCalculationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val plotName: String,
    val ownerName: String = "",
    val mouzaOrKhatian: String = "",
    val surveyDate: Long = System.currentTimeMillis(),
    val sidesCount: Int,
    val method: String,
    val areaSqFt: Double,
    val perimeterFt: Double,
    val primaryUnit: String,
    val notes: String = "",
    val isExact: Boolean = true,
    val serializedData: String = ""
)
