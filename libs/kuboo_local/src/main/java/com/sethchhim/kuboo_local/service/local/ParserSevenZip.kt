package com.sethchhim.kuboo_local.service.local

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

class ParserSevenZip : ParserBase(), Parser {

    private var mEntries: List<SevenZArchiveEntry> = emptyList()
    private var mSevenZFile: SevenZFile? = null

    @Throws(IOException::class)
    override fun parse(file: File) {
        val sevenZFile = SevenZFile(file)
        mSevenZFile = sevenZFile
        val images = ArrayList<SevenZArchiveEntry>()
        for (entry in sevenZFile.entries) {
            if (entry.isDirectory) continue
            if (isImage(entry.name)) images.add(entry)
            if (isComicInfo(entry.name)) handleComicInfo(sevenZFile.getInputStream(entry))
        }
        mEntries = images.sortedWith(compareBy(NATURAL_ORDER) { it.name })
    }

    override fun numPages() = mEntries.size

    // A page is read when asked for, so the whole archive never sits in memory.
    // shortcut: a solid cb7 is one compressed block, so going back a page decompresses from its start (slow on big files).
    @Throws(IOException::class)
    override fun getPage(num: Int): InputStream {
        val sevenZFile = mSevenZFile ?: throw IOException("Archive is not open")
        synchronized(this) {
            return ByteArrayInputStream(sevenZFile.getInputStream(mEntries[num]).use { it.readBytes() })
        }
    }

    @Throws(IOException::class)
    override fun destroy() = synchronized(this) {
        mSevenZFile?.close()
        mSevenZFile = null
    }

}
