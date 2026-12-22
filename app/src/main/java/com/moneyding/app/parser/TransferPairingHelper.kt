package com.moneyding.app.parser

import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import java.util.Locale
import kotlin.math.abs

/**
 * Matches opposite-direction same-amount transactions across different banking/e-wallet apps
 * within a 15-minute window so internal transfers are not double-counted as expense + income.
 */
object TransferPairingHelper {

    const val PAIR_WINDOW_MS = 15 * 60 * 1000L

    private val nonAppSources = setOf("manual", "bill", "wishlist", "import")

    private val incomingHints = listOf(
        "received", "you've received", "you have received", "credited", "money received",
        "duitnow received", "diterima", "dikreditkan", "cash in", "cashed in", "go+",
        "goplus", "fund transfer", "incoming", "reload", "top up", "top-up", "topup"
    )

    private val outgoingHints = listOf(
        "paid", "payment", "spent", "deducted", "debited", "sent", "transferred",
        "reload", "top up", "top-up", "topup", "dibayar", "pembayaran", "bayaran",
        "tolak", "self transfer"
    )

    enum class Direction { OUTGOING, INCOMING, UNKNOWN }

    fun directionOf(type: TransactionType, rawText: String, note: String): Direction {
        return when (type) {
            TransactionType.EXPENSE -> Direction.OUTGOING
            TransactionType.INCOME -> Direction.INCOMING
            TransactionType.TRANSFER -> {
                val lower = "$rawText $note".lowercase(Locale.ROOT)
                val hasIn = incomingHints.any { lower.contains(it) }
                val hasOut = outgoingHints.any { lower.contains(it) }
                when {
                    lower.contains("for fund transfer") || lower.contains("incoming") || lower.contains("received") -> Direction.INCOMING
                    hasOut && !hasIn -> Direction.OUTGOING
                    hasIn && !hasOut -> Direction.INCOMING
                    lower.contains("reload") || lower.contains("top up") || lower.contains("top-up") || lower.contains("topup") -> Direction.OUTGOING
                    else -> Direction.UNKNOWN
                }
            }
        }
    }

    fun findMatch(
        newTimestamp: Long,
        newAmountCents: Long,
        newType: TransactionType,
        newSourceApp: String,
        newRawText: String,
        newNote: String,
        candidates: List<Transaction>,
        windowMs: Long = PAIR_WINDOW_MS
    ): Transaction? {
        val newSrcNorm = newSourceApp.trim().lowercase(Locale.ROOT)
        if (newSrcNorm.isEmpty() || newSrcNorm in nonAppSources) return null
        if (newAmountCents <= 0L) return null

        val newDir = directionOf(newType, newRawText, newNote)
        if (newDir == Direction.UNKNOWN) return null

        return candidates
            .filter { cand ->
                val candSrcNorm = cand.sourceApp.trim().lowercase(Locale.ROOT)
                if (candSrcNorm.isEmpty() || candSrcNorm in nonAppSources) return@filter false
                if (candSrcNorm == newSrcNorm) return@filter false
                if (cand.amountCents != newAmountCents) return@filter false
                if (abs(cand.timestamp - newTimestamp) > windowMs) return@filter false
                // Skip if both are already TRANSFER
                if (newType == TransactionType.TRANSFER && cand.type == TransactionType.TRANSFER) return@filter false

                val candDir = directionOf(cand.type, cand.rawText, cand.note)
                (newDir == Direction.OUTGOING && candDir == Direction.INCOMING) ||
                    (newDir == Direction.INCOMING && candDir == Direction.OUTGOING)
            }
            .minByOrNull { abs(it.timestamp - newTimestamp) }
    }

    fun appendPairNote(existingNote: String, otherSourceApp: String): String {
        val tag = "Paired: $otherSourceApp"
        val trimmed = existingNote.trim()
        return when {
            trimmed.isEmpty() -> tag
            trimmed.contains(tag, ignoreCase = true) -> trimmed
            else -> "$trimmed · $tag"
        }
    }
}
