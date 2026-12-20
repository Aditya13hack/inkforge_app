package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme

/** State carried into a Rescan-to-fix session from Play or Result (Part I9). */
data class RescanCarryOver(
    val previousRules: List<Rule>,
    val themeOverride: Theme?,
    val coinsCollected: Int,
    val deaths: Int,
    val lastGroundedNorm: Pair<Float, Float>?,
    val keepPreviousRules: Boolean = true,
)

/** Resolved parameters applied to the rebuilt level after Rescan-to-fix. */
data class ResolvedRescan(
    val rules: List<Rule>,
    val theme: Theme,
    val initialCoins: Int,
    val initialDeaths: Int,
    val overrideSpawnNorm: Pair<Float, Float>?,
)

/** Pure carry-over resolver for Rescan-to-fix (Part I9). */
object RescanResolver {
    fun resolve(
        carry: RescanCarryOver,
        newStripRules: List<Rule>,
        defaultTheme: Theme,
    ): ResolvedRescan {
        val mergedRules = when {
            newStripRules.isNotEmpty() -> newStripRules
            carry.keepPreviousRules -> carry.previousRules
            else -> emptyList()
        }
        return ResolvedRescan(
            rules = mergedRules,
            theme = carry.themeOverride ?: defaultTheme,
            initialCoins = carry.coinsCollected,
            initialDeaths = carry.deaths,
            overrideSpawnNorm = carry.lastGroundedNorm,
        )
    }
}
