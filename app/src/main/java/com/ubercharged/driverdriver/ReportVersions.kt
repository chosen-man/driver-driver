package com.ubercharged.driverdriver

internal data class VersionOptions(
    val games: List<Pair<String, Int>>, val eden: List<Pair<String, Int>>,
)

internal data class ReportVersions(val game: String? = null, val eden: String? = null) {
    val filtered get() = game != null || eden != null
    fun applyTo(rows: List<CommunityReport>) = if (!filtered) rows else rows.filter {
        (game == null || game == it.gameVersion) && (eden == null || eden == it.emulatorVersion)
    }

    // Count loaded reports after the hardware filter and the *other* version filter.
    // A selection does not eliminate its own alternatives. These labels are claims
    // from players, never matched to a local installation or sent to an API.
    fun options(rows: List<CommunityReport>): VersionOptions {
        val games = mutableMapOf<String, Int>()
        val builds = mutableMapOf<String, Int>()
        for (row in rows) {
            if (eden == null || eden == row.emulatorVersion) games.countVersion(row.gameVersion)
            if (game == null || game == row.gameVersion) builds.countVersion(row.emulatorVersion)
        }
        return VersionOptions(games.ranked(), builds.ranked())
    }

    private fun MutableMap<String, Int>.countVersion(label: String) {
        // The free-text game_version field sometimes contains the game's title.
        if (version.containsMatchIn(label)) this[label] = (this[label] ?: 0) + 1
    }

    private fun Map<String, Int>.ranked() = toList().sortedByDescending { it.second }

    private companion object {
        val version = Regex("""^[vV]?[0-9]+\.[0-9]+""")
    }
}
