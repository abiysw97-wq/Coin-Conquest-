package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Expense
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC, id DESC")
    suspend fun getAllSnapshot(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: Expense): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(expenses: List<Expense>)

    @Update
    suspend fun update(expense: Expense)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE expenses SET folder = :newFolder WHERE LOWER(folder) = LOWER(:oldFolder)")
    suspend fun renameFolder(oldFolder: String, newFolder: String)

    @Query("SELECT receiptImagePath FROM expenses WHERE LOWER(folder) = LOWER(:folder) AND receiptImagePath IS NOT NULL")
    suspend fun getReceiptPathsForFolder(folder: String): List<String>

    @Query("DELETE FROM expenses WHERE LOWER(folder) = LOWER(:folder)")
    suspend fun deleteByFolder(folder: String)

    @Query("UPDATE expenses SET walletId = NULL WHERE walletId = :walletId")
    suspend fun clearWalletId(walletId: Long)

    @Query("UPDATE expenses SET walletId = NULL WHERE LOWER(folder) = LOWER(:folder)")
    suspend fun clearWalletIdForFolder(folder: String)

    @Query("DELETE FROM expenses WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT receiptImagePath FROM expenses WHERE id IN (:ids) AND receiptImagePath IS NOT NULL")
    suspend fun getReceiptPathsForIds(ids: List<Long>): List<String>

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
