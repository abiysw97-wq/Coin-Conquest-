package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val merchant: String,
    val amount: Double,
    val currency: String = "IDR",
    val date: String,
    val category: String,
    val notes: String = "",
    val receiptImagePath: String? = null,
    val folder: String = DEFAULT_FOLDER,
    val walletId: Long? = null,
    val isIncome: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_FOLDER = "Personal"
    }
}
