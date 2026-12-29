package com.notes.notes.data

import org.junit.Assert.*
import org.junit.Test

class DownloadNamesTest {
    @Test fun completedPendingAndNewNamesAreReservedTogether() {
        val names = DownloadNames(sequenceOf("Report.pdf", "report (1).pdf"))
        assertEquals("report (2).PDF", names.allocate("report.PDF"))
        names.reserve("report (3).PDF")
        assertEquals("REPORT (4).pdf", names.allocate("REPORT.pdf"))
        assertEquals(".env", names.allocate(".env"))
        assertEquals(".env (1)", names.allocate(".env"))
        assertEquals("archive.tar.gz", names.allocate("archive.tar.gz"))
        assertEquals("archive.tar (1).gz", names.allocate("archive.tar.gz"))
    }

    @Test fun localSanitizationAndUnicodeDoNotCauseOverwrites() {
        val names = DownloadNames(sequenceOf("a_b.txt", "café.pdf"))
        assertEquals("a_b (1).txt", names.allocate("a:b.txt"))
        assertEquals("cafe\u0301 (1).pdf", names.allocate("cafe\u0301.pdf"))
        val long = "笔记😀".repeat(30) + ".docx"
        val first = names.allocate(long)
        val second = names.allocate(long)
        assertTrue(first.endsWith(".docx"))
        assertTrue(second.endsWith(" (1).docx"))
        for (name in listOf(first, second)) {
            assertTrue(name.toByteArray().size <= 255)
            assertEquals(name, name.toByteArray().decodeToString())
        }
    }
}
