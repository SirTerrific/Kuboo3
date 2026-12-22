package com.sethchhim.kuboo_local.service.local

import com.sethchhim.kuboo_local.model.ChapterInfo
import com.sethchhim.kuboo_local.service.handler.HandlerComicInfo
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.InputStream
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory

private val NAME_CHUNK = Regex("\\d+|\\D+")

/** Page order as a reader expects it: page2 before page10. */
internal val NATURAL_ORDER = Comparator<String> { first, second ->
    val a = NAME_CHUNK.findAll(first).map { it.value }.toList()
    val b = NAME_CHUNK.findAll(second).map { it.value }.toList()
    for (i in 0 until minOf(a.size, b.size)) {
        val result = if (a[i][0].isDigit() && b[i][0].isDigit()) {
            val x = a[i].trimStart('0')
            val y = b[i].trimStart('0')
            if (x.length != y.length) x.length - y.length else x.compareTo(y)
        } else a[i].compareTo(b[i], ignoreCase = true)
        if (result != 0) return@Comparator result
    }
    if (a.size != b.size) a.size - b.size else first.compareTo(second)
}

open class ParserBase {

    var filePath = ""
    var chapterInfo = ChapterInfo()

    fun isImage(filename: String) = filename.lowercase().matches(".*\\.(jpg|jpeg|bmp|gif|png|webp)$".toRegex())

    fun isComicInfo(filename: String) = filename.equals("comicinfo.xml", ignoreCase = true)

    fun handleComicInfo(inputStream: InputStream) {
        val comicInfoString = inputStream.bufferedReader().use { it.readText() }
        try {
            SAXParserFactory.newInstance().newSAXParser().parse(InputSource(StringReader(comicInfoString)), HandlerComicInfo(chapterInfo))
        } catch (e: SAXException) {
            e.printStackTrace()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

}