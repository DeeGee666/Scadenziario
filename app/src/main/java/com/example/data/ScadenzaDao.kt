package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScadenzaDao {
    @Query("SELECT * FROM scadenze ORDER BY data_iso ASC, nome COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ScadenzaEntity>>

    @Query("SELECT * FROM scadenze")
    suspend fun getAllOnce(): List<ScadenzaEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ScadenzaEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<ScadenzaEntity>)

    @Update
    suspend fun update(entity: ScadenzaEntity)

    @Query("DELETE FROM scadenze WHERE id = :id")
    suspend fun deleteById(id: Long)
}
