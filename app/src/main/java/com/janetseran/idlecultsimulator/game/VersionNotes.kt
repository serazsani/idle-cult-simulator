package com.janetseran.idlecultsimulator.game

data class VersionNote(
    val version: String,
    val notes: List<String>
)

object VersionNotes {
    val ALL: List<VersionNote> = listOf(
        VersionNote(
            version = "1.00",
            notes = listOf(
                "Initial release of Idle Cult Simulator!",
                "Recruit followers, generate faith, and expand your cult."
            )
        ),
        VersionNote(
            version = "1.01",
            notes = listOf(
                "Lots of balance updates",
                "Visual bug fixes"
            )
        ),
        VersionNote(
            version = "1.02",
            notes = listOf(
                "Introduced the Compound and items",
                "Quests are here!"
            )
        ),
        VersionNote(
            version = "1.03",
            notes = listOf(
                "Finally fixed conversion numbers",
                "Total Eldritch points increase income now",
                "Added item popups"
            )
        ),
        VersionNote(
            version = "1.04",
            notes = listOf(
                "Achievements are here!",
                "Version upgrade notes enhancement"
            )
        ),
        VersionNote(
            version = "1.05",
            notes = listOf(
                "Upgrade balance changes",
                "Status bar!"
            )
        ),
        VersionNote(
            version = "1.06",
            notes = listOf(
                "Updated settlement scaling",
                "Quests balancing"
            )
        ),
        VersionNote(
            version = "1.07",
            notes = listOf(
                "Updated some upgrades",
                "Two new upgrades",
                "New achievement"
            )
        ),
        VersionNote(
            version = "1.08",
            notes = listOf(
                "Fixed offline calculation",
                "Some more resident balancing",
                "Buy all!"
            )
        ),
        VersionNote(
            version = "1.09",
            notes = listOf(
                "Auto Sacrifice is here!",
                "Some town scaling adjustments"
            )
        ),
        VersionNote(
            version = "1.10",
            notes = listOf(
                "Auto Sacrifice now has a limit",
                "Updated offline progress and daily reward popup"
            )
        ),
        VersionNote(
            version = "1.11",
            notes = listOf(
                "Added a tutorial for new players"
            )
        ),
        VersionNote(
            version = "1.12",
            notes = listOf(
                "Huge sacrifice yield buff!"
            )
        ),
        VersionNote(
            version = "1.13",
            notes = listOf(
                "Fixed preacher batch conversion"
            )
        )
    )

    /**
     * Compares two semantic version strings (e.g. "1.00" vs "1.04").
     * Returns negative if v1 < v2, zero if equal, positive if v1 > v2.
     */
    fun compareVersions(v1: String, v2: String): Int {
        val parts1 = v1.split(".").mapNotNull { it.toIntOrNull() }
        val parts2 = v2.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(parts1.size, parts2.size)
        for (i in 0 until maxLen) {
            val p1 = parts1.getOrElse(i) { 0 }
            val p2 = parts2.getOrElse(i) { 0 }
            if (p1 != p2) return p1.compareTo(p2)
        }
        return 0
    }

    /**
     * Returns all VersionNotes for versions strictly greater than [lastSeenVersion]
     * up to and including [currentVersionName].
     */
    fun getNotesSince(lastSeenVersion: String?, currentVersionName: String): List<VersionNote> {
        if (lastSeenVersion == null) {
            return emptyList()
        }
        return ALL.filter { note ->
            compareVersions(note.version, lastSeenVersion) > 0 &&
                    compareVersions(note.version, currentVersionName) <= 0
        }
    }
}
