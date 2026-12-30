package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Wallet
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY id ASC")
    fun observeAll(): Flow<List<Wallet>>

    @Query("SELECT * FROM wallets ORDER BY id ASC")
    suspend fun getAllSnapshot(): List<Wallet>

    @Query("SELECT * FROM wallets WHERE LOWER(pocketId) = LOWER(:pocketId) ORDER BY id ASC")
    fun observeByPocket(pocketId: String): Flow<List<Wallet>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: Wallet): Long

    @Update
    suspend fun update(wallet: Wallet)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE wallets SET pocketId = :newPocket WHERE LOWER(pocketId) = LOWER(:oldPocket)")
    suspend fun renamePocket(oldPocket: String, newPocket: String)

    @Query("DELETE FROM wallets WHERE LOWER(pocketId) = LOWER(:pocketId)")
    suspend fun deleteByPocket(pocketId: String)
}
