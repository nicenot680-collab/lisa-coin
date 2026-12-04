package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CoinDao {
    @Query("SELECT * FROM coin_specifications ORDER BY faceValueCents ASC, mintYearsStart ASC")
    fun getAllSpecifications(): Flow<List<CoinSpecificationEntity>>

    @Query("SELECT * FROM coin_specifications")
    suspend fun getAllSpecificationsOnce(): List<CoinSpecificationEntity>

    @Query("SELECT * FROM coin_specifications WHERE id = :specId LIMIT 1")
    suspend fun getSpecificationById(specId: Int): CoinSpecificationEntity?

    @Query("SELECT COUNT(*) FROM coin_specifications")
    suspend fun getSpecificationCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpecifications(specs: List<CoinSpecificationEntity>)

    @Query("SELECT * FROM SavedFinds ORDER BY createdAtMillis DESC")
    fun getAllSavedFinds(): Flow<List<SavedFindEntity>>

    @Query("SELECT * FROM SavedFinds WHERE id = :findId LIMIT 1")
    suspend fun getSavedFindById(findId: Long): SavedFindEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedFind(find: SavedFindEntity): Long

    @Update
    suspend fun updateSavedFind(find: SavedFindEntity)

    @Query("UPDATE SavedFinds SET userNotes = :notes WHERE id = :findId")
    suspend fun updateNotes(findId: Long, notes: String)

    @Query("UPDATE SavedFinds SET isHighInterest = :isHighInterest WHERE id = :findId")
    suspend fun updateHighInterest(findId: Long, isHighInterest: Boolean)

    @Query("DELETE FROM SavedFinds WHERE id = :findId")
    suspend fun deleteSavedFindById(findId: Long)
}
