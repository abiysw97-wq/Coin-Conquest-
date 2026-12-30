package com.example.util

import com.example.data.model.Wallet
import java.util.Locale

/**
 * Matches a detected receipt payment method (or brief receipt notes) against the Wallets
 * belonging to the selected Pocket using case-insensitive exact and substring matching.
 */
object WalletMatcher {
    private val nonAlnumRegex = Regex("[^a-z0-9]+")

    fun matchWalletId(
        walletsInPocket: List<Wallet>,
        paymentMethod: String?,
        notes: String? = null
    ): Long? {
        if (walletsInPocket.isEmpty()) return null

        val candidateHints = listOfNotNull(
            paymentMethod?.trim()?.takeIf { it.isNotBlank() },
            notes?.trim()?.takeIf { it.isNotBlank() }
        )
        if (candidateHints.isEmpty()) return null

        val normalizedWallets = walletsInPocket.mapNotNull { wallet ->
            val norm = normalize(wallet.name)
            if (norm.length < 2) null else wallet to norm
        }
        if (normalizedWallets.isEmpty()) return null

        for (rawHint in candidateHints) {
            val normHint = normalize(rawHint)
            if (normHint.isBlank()) continue

            // 1. Exact normalized match
            normalizedWallets.firstOrNull { (_, normName) -> normName == normHint }?.let {
                return it.first.id
            }

            // 2. Word-boundary / phrase match, preferring the longest matching Wallet name
            val boundaryMatches = normalizedWallets.filter { (_, normName) ->
                val paddedHint = " $normHint "
                val paddedName = " $normName "
                paddedHint.contains(paddedName) || (normHint.length >= 3 && paddedName.contains(paddedHint))
            }
            if (boundaryMatches.isNotEmpty()) {
                return boundaryMatches.maxByOrNull { it.second.length }?.first?.id
            }

            // 3. Compact alphanumeric substring match (e.g. "m-BCA" -> "mbca", "Sea Bank" -> "seabank")
            val compactHint = normHint.replace(" ", "")
            val compactMatches = normalizedWallets.filter { (_, normName) ->
                val compactName = normName.replace(" ", "")
                compactName.length >= 3 && compactHint.contains(compactName)
            }
            if (compactMatches.isNotEmpty()) {
                return compactMatches.maxByOrNull { it.second.length }?.first?.id
            }
        }

        return null
    }

    private fun normalize(value: String): String =
        value
            .lowercase(Locale.US)
            .replace(nonAlnumRegex, " ")
            .trim()
}
