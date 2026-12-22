package com.sethchhim.kuboo_local.service.local

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarFile
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

class ParserTar : ParserBase(), Parser {

    private var mEntries: List<TarArchiveEntry> = emptyList()
    private var mTarFile: TarFile? = null

    @Throws(IOException::class)
    override fun parse(file: File) {
        val tarFile = TarFile(file)
        mTarFile = tarFile
        val images = ArrayList<TarArchiveEntry>()
        for (entry in tarFile.entries) {
            if (entry.isDirectory) continue
            if (isImage(entry.name)) images.add(entry)
            if (isComicInfo(entry.name)) handleComicInfo(tarFile.getInputStream(entry))
        }
        mEntries = images.sortedWith(compareBy(NATURAL_ORDER) { it.name })
    }

    override fun numPages() = mEntries.size

    @Throws(IOException::class)
    override fun getPage(num: Int): InputStream {
        val tarFile = mTarFile ?: throw IOException("Archive is not open")
        synchronized(this) {
            return ByteArrayInputStream(tarFile.getInputStream(mEntries[num]).use { it.readBytes() })
        }
    }

    @Throws(IOException::class)
    override fun destroy() = synchronized(this) {
        mTarFile?.close()
        mTarFile = null
    }

}
