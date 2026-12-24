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
                "Initial release of Cult Simulator Idle!",
                "Recruit followers, generate faith, and expand your cult."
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
