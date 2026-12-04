package com.sethchhim.kuboo_local.service.local

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ParserArchiveTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val page1 = byteArrayOf(1, 2, 3)
    private val page2 = byteArrayOf(4, 5)

    private fun tar(): File = folder.newFile("book.cbt").also { file ->
        TarArchiveOutputStream(FileOutputStream(file)).use { out ->
            out.putArchiveEntry(TarArchiveEntry("Tome1/"))
            out.closeArchiveEntry()
            for ((name, bytes) in listOf("Tome1/b.png" to page2, "Tome1/a.png" to page1)) {
                out.putArchiveEntry(TarArchiveEntry(name).apply { size = bytes.size.toLong() })
                out.write(bytes)
                out.closeArchiveEntry()
            }
        }
    }

    private fun sevenZ(): File = folder.newFile("book.cb7").also { file ->
        SevenZOutputFile(file).use { out ->
            out.putArchiveEntry(SevenZArchiveEntry().apply { name = "Tome1/"; isDirectory = true })
            out.closeArchiveEntry()
            for ((name, bytes) in listOf("Tome1/b.png" to page2, "Tome1/a.png" to page1)) {
                out.putArchiveEntry(SevenZArchiveEntry().apply { this.name = name; size = bytes.size.toLong() })
                out.write(bytes)
                out.closeArchiveEntry()
            }
        }
    }

    private fun zip(): File = folder.newFile("book.cbz").also { file ->
        ZipOutputStream(FileOutputStream(file)).use { out ->
            out.putNextEntry(ZipEntry("Tome1/"))
            out.closeEntry()
            for ((name, bytes) in listOf("Tome1/b.png" to page2, "Tome1/a.png" to page1)) {
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
                out.closeEntry()
            }
        }
    }

    private fun check(parser: Parser, file: File) {
        parser.parse(file)
        assertEquals(2, parser.numPages())
        assertArrayEquals(page1, parser.getPage(0).readBytes())
        assertArrayEquals(page2, parser.getPage(1).readBytes())
        parser.destroy()
    }

    // A folder entry used to make the loop spin forever.
    @Test(timeout = 5000)
    fun tarWithFolderListsItsPages() = check(ParserTar(), tar())

    @Test(timeout = 5000)
    fun sevenZWithFolderListsItsPages() = check(ParserSevenZip(), sevenZ())

    @Test(timeout = 5000)
    fun zipWithFolderListsItsPages() = check(ParserZip(), zip())

    @Test
    fun brokenArchiveLeavesZeroPagesInsteadOfCrashing() {
        val file = folder.newFile("broken.cbz").apply { writeText("not an archive") }
        val parser = com.sethchhim.kuboo_local.task.Task_LocalFileParser(file.path).parser
        assertEquals(0, parser.numPages())
        parser.destroy()
    }
}
