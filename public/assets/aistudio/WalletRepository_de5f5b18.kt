package com.example.data.repository

import com.example.data.local.WalletDao
import com.example.data.model.Wallet
import kotlinx.coroutines.flow.Flow

class WalletRepository(private val walletDao: WalletDao) {
    val allWallets: Flow<List<Wallet>> = walletDao.observeAll()

    suspend fun getAllSnapshot(): List<Wallet> = walletDao.getAllSnapshot()

    fun observeByPocket(pocketId: String): Flow<List<Wallet>> = walletDao.observeByPocket(pocketId)

    suspend fun save(wallet: Wallet): Long =
        if (wallet.id == 0L) {
            walletDao.insert(wallet)
        } else {
            walletDao.update(wallet)
            wallet.id
        }

    suspend fun deleteById(id: Long) = walletDao.deleteById(id)

    suspend fun renamePocket(oldPocket: String, newPocket: String) =
        walletDao.renamePocket(oldPocket, newPocket)

    suspend fun deleteByPocket(pocketId: String) = walletDao.deleteByPocket(pocketId)
}
