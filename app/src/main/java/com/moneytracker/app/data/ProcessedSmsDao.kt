package com.moneytracker.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.moneytracker.app.model.ProcessedSmsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProcessedSmsDao {
    @Query("SELECT * FROM processed_sms ORDER BY dateMillis DESC")
    fun getAllSms(): Flow<List<ProcessedSmsEntity>>

    @Query("SELECT * FROM processed_sms ORDER BY dateMillis DESC")
    suspend fun getAllSnapshot(): List<ProcessedSmsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ProcessedSmsEntity>)

    @Query("SELECT * FROM processed_sms WHERE isDismissed = 0 ORDER BY isAdded ASC, dateMillis DESC")
    fun getVisibleSms(): Flow<List<ProcessedSmsEntity>>

    @Query("SELECT * FROM processed_sms WHERE smsHash = :hash LIMIT 1")
    suspend fun getByHash(hash: String): ProcessedSmsEntity?

    @Query("SELECT * FROM processed_sms WHERE linkedTransactionId = :txId LIMIT 1")
    suspend fun getByTransactionId(txId: Long): ProcessedSmsEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<ProcessedSmsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ProcessedSmsEntity)

    @Update
    suspend fun update(item: ProcessedSmsEntity)

    @Query("UPDATE processed_sms SET isAdded = 0, linkedTransactionId = NULL WHERE smsHash = :hash")
    suspend fun markUnaddedByHash(hash: String)

    @Query("UPDATE processed_sms SET isAdded = 0, linkedTransactionId = NULL WHERE linkedTransactionId = :txId")
    suspend fun markUnaddedByTransactionId(txId: Long)

    @Query("DELETE FROM processed_sms")
    suspend fun deleteAll()
}
