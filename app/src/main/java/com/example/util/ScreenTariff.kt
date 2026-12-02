package com.example.util

import kotlin.math.ceil

/** One row of the screen tabulator: public prices for a supplier cost up to [maxCost]. */
data class TariffTier(
    val maxCost: Int,
    val base: Double,
    val d10: Double,
    val d15: Double,
    val d20: Double,
    val d25: Double
)

/**
 * Shop pricing table for screens (internal use). The public base price depends on the supplier cost range.
 * Discounts (10/15/20/25 percent) are fixed prices from the table; 25 percent is the maximum allowed.
 * For screens that cost more than the last range the table has no fixed price: the customer pays supplier
 * cost plus a labor surcharge. Prices from the table already include labor.
 *
 * The tiers and surcharges can be edited by the shop (see QuoterScreen) and are stored in preferences.
 */
object ScreenTariff {

    val DISCOUNTS = listOf(0, 10, 15, 20, 25)

    val DEFAULT_TIERS = listOf(
        TariffTier(199, 1000.0, 900.0, 850.0, 800.0, 750.0),
        TariffTier(350, 1100.0, 990.0, 935.0, 880.0, 825.0),
        TariffTier(500, 1250.0, 1125.0, 1062.0, 1000.0, 937.0),
        TariffTier(600, 1450.0, 1305.0, 1233.0, 1160.0, 1087.0),
        TariffTier(700, 1650.0, 1485.0, 1402.0, 1320.0, 1237.0),
        TariffTier(900, 1900.0, 1710.0, 1615.0, 1520.0, 1425.0)
    )

    /** Surcharge added to supplier cost above the last tier: up to 1499, up to 1999, and above. */
    val DEFAULT_SURCHARGES = listOf(600.0, 800.0, 1000.0)

    @Volatile
    var tiers: List<TariffTier> = DEFAULT_TIERS
        private set

    @Volatile
    var surcharges: List<Double> = DEFAULT_SURCHARGES
        private set

    private const val MIN_COST = 150

    fun update(newTiers: List<TariffTier>, newSurcharges: List<Double>) {
        if (newTiers.isNotEmpty()) tiers = newTiers.sortedBy { it.maxCost }
        if (newSurcharges.size == 3) surcharges = newSurcharges
    }

    fun reset() {
        tiers = DEFAULT_TIERS
        surcharges = DEFAULT_SURCHARGES
    }

    /** "max,base,d10,d15,d20,d25|...;s1,s2,s3" */
    fun encode(): String =
        tiers.joinToString("|") { "${it.maxCost},${it.base},${it.d10},${it.d15},${it.d20},${it.d25}" } +
            ";" + surcharges.joinToString(",")

    /** Restores a table saved with [encode]. Invalid text leaves the defaults. */
    fun load(text: String?) {
        if (text.isNullOrBlank()) return
        try {
            val parts = text.split(";")
            val parsedTiers = parts[0].split("|").map { row ->
                val v = row.split(",")
                TariffTier(v[0].toInt(), v[1].toDouble(), v[2].toDouble(), v[3].toDouble(), v[4].toDouble(), v[5].toDouble())
            }
            val parsedSurcharges = parts[1].split(",").map { it.toDouble() }
            update(parsedTiers, parsedSurcharges)
        } catch (_: Exception) {
            reset()
        }
    }

    fun isScreen(category: String): Boolean =
        category.equals("Pantalla", ignoreCase = true) || category.equals("Display", ignoreCase = true)

    /** Customer price for a screen, or null when the table does not cover that cost (below 150). */
    fun price(cost: Double, discountPercent: Int): Double? {
        val rounded = ceil(cost).toInt()
        if (rounded < MIN_COST) return null
        val current = tiers
        if (rounded > current.last().maxCost) {
            val s = surcharges
            val surcharge = when {
                rounded <= 1499 -> s[0]
                rounded <= 1999 -> s[1]
                else -> s[2]
            }
            return cost + surcharge
        }
        val tier = current.first { rounded <= it.maxCost }
        return when (discountPercent) {
            10 -> tier.d10
            15 -> tier.d15
            20 -> tier.d20
            25 -> tier.d25
            else -> tier.base
        }
    }
}
