package com.janetseran.idlecultsimulator

import com.janetseran.idlecultsimulator.game.VersionNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionNotesTest {

    @Test
    fun testCompareVersions() {
        assertTrue(VersionNotes.compareVersions("1.00", "1.01") < 0)
        assertTrue(VersionNotes.compareVersions("1.01", "1.00") > 0)
        assertEquals(0, VersionNotes.compareVersions("1.04", "1.04"))
        assertTrue(VersionNotes.compareVersions("1.04", "1.10") < 0)
        assertTrue(VersionNotes.compareVersions("1.09", "1.10") < 0)
        assertEquals(0, VersionNotes.compareVersions("1.0", "1.00"))
    }

    @Test
    fun testGetNotesSinceSingleVersion() {
        // Player was on 1.03, now on 1.04
        val notes = VersionNotes.getNotesSince("1.03", "1.04")
        assertEquals(1, notes.size)
        assertEquals("1.04", notes[0].version)
        assertEquals(listOf("Achievements are here!", "Version upgrade notes enhancement"), notes[0].notes)
    }

    @Test
    fun testGetNotesSinceMultipleMissedVersions() {
        // Player was on 1.01, now on 1.04 (missed 1.02, 1.03, 1.04)
        val notes = VersionNotes.getNotesSince("1.01", "1.04")
        assertEquals(3, notes.size)
        assertEquals("1.02", notes[0].version)
        assertEquals("1.03", notes[1].version)
        assertEquals("1.04", notes[2].version)
    }

    @Test
    fun testGetNotesSinceUpToDate() {
        // Player was on 1.04, still on 1.04
        val notes = VersionNotes.getNotesSince("1.04", "1.04")
        assertTrue(notes.isEmpty())
    }

    @Test
    fun testGetNotesSinceNewInstall() {
        // Fresh install (lastSeenVersion is null)
        val notes = VersionNotes.getNotesSince(null, "1.04")
        assertTrue(notes.isEmpty())
    }
}
