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

        val root = PathSegment(0, 2, "root")
        val parent = DirectoryListing(listOf(DirectoryEntry(7, "notes")), emptyList(), listOf(root))
        val fileTarget = DiskLocation(7, false)
        val folderTarget = DiskLocation(7, true)
        assertFalse(parent.matchesLocation(2, fileTarget))
        assertFalse(parent.matchesLocation(2, folderTarget))
        val both = parent.copy(files = listOf(FileEntry(7, "notes", "", "", "")))
        assertTrue(both.matchesLocation(2, fileTarget))
        assertFalse(both.matchesLocation(3, fileTarget))

        val opened = DirectoryListing(emptyList(), emptyList(), listOf(root, PathSegment(1, 7, "notes")))
        assertTrue(opened.matchesLocation(2, folderTarget))
        assertFalse(opened.matchesLocation(3, folderTarget))
        assertFalse(opened.matchesLocation(2, fileTarget))
        assertFalse(opened.copy(paths = emptyList()).matchesLocation(2, folderTarget))
    }
}
