package com.example.data.model

data class ParsedReceipt(
    val merchant: String,
    val amount: Double,
    val currency: String,
    val date: String,
    val category: ExpenseCategory,
    val notes: String,
    val paymentMethod: String = "",
    val isIncome: Boolean = false
)
