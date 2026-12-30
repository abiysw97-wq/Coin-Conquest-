package com.example.data.repository

import com.example.data.local.ExpenseDao
import com.example.data.model.Expense
import kotlinx.coroutines.flow.Flow

class ExpenseRepository(private val expenseDao: ExpenseDao) {
    val allExpenses: Flow<List<Expense>> = expenseDao.observeAll()

    suspend fun getAllSnapshot(): List<Expense> = expenseDao.getAllSnapshot()

    suspend fun save(expense: Expense): Long =
        if (expense.id == 0L) {
            expenseDao.insert(expense)
        } else {
            expenseDao.update(expense)
            expense.id
        }

    suspend fun importAll(expenses: List<Expense>) {
        if (expenses.isNotEmpty()) {
            expenseDao.insertAll(expenses)
        }
    }

    suspend fun deleteById(id: Long) = expenseDao.deleteById(id)

    suspend fun renameFolder(oldFolder: String, newFolder: String) =
        expenseDao.renameFolder(oldFolder, newFolder)

    suspend fun getReceiptPathsForFolder(folder: String): List<String> =
        expenseDao.getReceiptPathsForFolder(folder)

    suspend fun deleteByFolder(folder: String) = expenseDao.deleteByFolder(folder)

    suspend fun clearWalletId(walletId: Long) = expenseDao.clearWalletId(walletId)

    suspend fun clearWalletIdForFolder(folder: String) = expenseDao.clearWalletIdForFolder(folder)

    suspend fun deleteByIds(ids: List<Long>) {
        if (ids.isNotEmpty()) {
            expenseDao.deleteByIds(ids)
        }
    }

    suspend fun getReceiptPathsForIds(ids: List<Long>): List<String> =
        if (ids.isNotEmpty()) expenseDao.getReceiptPathsForIds(ids) else emptyList()

    suspend fun updateAll(expenses: List<Expense>) {
        if (expenses.isNotEmpty()) {
            expenseDao.insertAll(expenses)
        }
    }
}
