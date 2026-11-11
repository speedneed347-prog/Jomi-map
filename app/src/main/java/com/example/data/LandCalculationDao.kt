package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface LandCalculationDao {
    @Query("SELECT * FROM land_calculations ORDER BY surveyDate DESC")
    fun getAllCalculations(): Flow<List<LandCalculationEntity>>

    @Query("SELECT * FROM land_calculations WHERE id = :id LIMIT 1")
    suspend fun getCalculationById(id: Long): LandCalculationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalculation(entity: LandCalculationEntity): Long

    @Update
    suspend fun updateCalculation(entity: LandCalculationEntity)

    @Delete
    suspend fun deleteCalculation(entity: LandCalculationEntity)

    @Query("DELETE FROM land_calculations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE land_calculations SET plotName = :newName WHERE id = :id")
    suspend fun renameCalculation(id: Long, newName: String)

    @Query("DELETE FROM land_calculations")
    suspend fun clearAll()
}
