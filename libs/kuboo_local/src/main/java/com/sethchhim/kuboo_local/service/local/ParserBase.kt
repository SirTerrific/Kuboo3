package com.sethchhim.kuboo_local.service.local

import com.sethchhim.kuboo_local.model.ChapterInfo
import com.sethchhim.kuboo_local.service.handler.HandlerComicInfo
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.InputStream
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory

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