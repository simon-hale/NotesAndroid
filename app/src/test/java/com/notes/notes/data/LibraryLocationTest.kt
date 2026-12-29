package com.notes.notes.data

import com.notes.notes.core.DirectoryEntry
import com.notes.notes.core.DiskLocation
import com.notes.notes.core.FileEntry
import com.notes.notes.core.PathSegment
import org.junit.Assert.*
import org.junit.Test

class LibraryLocationTest {
    @Test fun sameNumericIdSurvivesPaginationAndRequiresTheCorrectTarget() {
        val file = FileHit(7, "notes", "1", 2, "/", "", "", false, false)
        val folder = file.copy(revision = "", directory = true)
        assertEquals(listOf(file, folder), listOf(file, folder, file).distinctBy { it.key })

        val listing = DirectoryListing(listOf(DirectoryEntry(7, "notes")), emptyList(), listOf(PathSegment(0, 2, "root")))
        assertTrue(listing.contains(2, DiskLocation(7, true)))
        assertFalse(listing.contains(2, DiskLocation(7, false)))
        assertFalse(listing.contains(3, DiskLocation(7, true)))
        val moved = listing.copy(directories = emptyList(), files = listOf(FileEntry(7, "notes", "", "", "")))
        assertFalse(moved.contains(2, DiskLocation(7, true)))
        assertTrue(moved.contains(2, DiskLocation(7, false)))
    }
}
