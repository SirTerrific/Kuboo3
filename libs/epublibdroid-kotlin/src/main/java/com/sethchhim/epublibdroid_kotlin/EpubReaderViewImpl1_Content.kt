package com.sethchhim.epublibdroid_kotlin

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.BitmapFactory
import android.util.AttributeSet
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.sethchhim.epublibdroid_kotlin.Settings.SCROLL_DURATION
import com.sethchhim.epublibdroid_kotlin.model.Chapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.siegmann.epublib.domain.Book
import nl.siegmann.epublib.domain.TOCReference
import nl.siegmann.epublib.epub.EpubReader
import nl.siegmann.epublib.service.MediatypeService
import java.io.*
import java.util.*

open class EpubReaderViewImpl1_Content @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) : EpubReaderViewImpl0_View(context, attrs, defStyleAttr) {

    private var isLoading = false
    private var chapterNumber = 0
    private var chapterList = ArrayList<Chapter>()
    private var progress = 0f
    private var pageNumber = 0
    private var resourceLocation = ""

    private var textSelectionMode = false
    private var actionModeCallback: SelectActionModeCallback? = null

    private lateinit var book: Book

    inner class SelectActionModeCallback : android.view.ActionMode.Callback {
        override fun onCreateActionMode(mode: android.view.ActionMode, menu: Menu): Boolean {
            Log.d("onCreateActionMode", "triggered")
            textSelectionMode = true
            epubReaderListener.onTextSelectionModeChangeListener(true)
            return true
        }

        override fun onPrepareActionMode(mode: android.view.ActionMode, menu: Menu): Boolean {
            Log.d("onPrepareActionMode", "triggered")
            return false
        }

        override fun onActionItemClicked(mode: android.view.ActionMode, item: MenuItem): Boolean {
            Log.d("onActionItemClicked", "triggered")
            return false
        }

        override fun onDestroyActionMode(mode: android.view.ActionMode) {
            Log.d("onDestroyActionMode", "triggered")
            epubReaderListener.onTextSelectionModeChangeListener(false)
            textSelectionMode = false
        }
    }

    /** False when the file cannot be read as a book. */
    fun openEpubFile(epubLocation: String): Boolean {
        var epubInputStream: InputStream? = null
        try {
            epubInputStream = BufferedInputStream(FileInputStream(epubLocation))
            this.book = EpubReader().readEpub(epubInputStream)
            val epub_temp_extraction_location = context.cacheDir.toString() + "/epub_temp_files"
            deleteFiles(File(epub_temp_extraction_location))
            if (!File(epub_temp_extraction_location).exists())
                File(epub_temp_extraction_location).mkdirs()
            try {
                downloadResource(epub_temp_extraction_location)
            } catch (e: Exception) {
                Log.e("Exception", e.message.orEmpty())
            }

            val dir1 = File(epub_temp_extraction_location + File.separator + "OEBPS")
            val resource_folder = book.opfResource.href.replace("content.opf", "").replace("/", "")
            val dir2 = File(epub_temp_extraction_location + File.separator + resource_folder)
            resourceLocation = if (dir1.exists() && dir1.isDirectory) {
                "file://" + epub_temp_extraction_location + File.separator + "OEBPS" + File.separator
            } else if (dir2.exists() && dir2.isDirectory && resource_folder != "") {
                "file://" + epub_temp_extraction_location + File.separator + resource_folder + File.separator
            } else {
                "file://" + epub_temp_extraction_location + File.separator
            }
            //Log.d("EpubReaderRL",resourceLocation);
            chapterList.clear()

            chapterList.addAll(spineChapters(book))
        } catch (e: Exception) {

        } finally {
            if (epubInputStream != null) {
                try {
                    epubInputStream.close()
                } catch (e: IOException) {
                    // ignore
                }

            }
        }
        return chapterList.isNotEmpty()
    }

    fun loadPosition(chapterNumber: Int, chapterProgress: Float) {
        epubReaderListener.onPositionLoading()
        validate(chapterNumber, chapterProgress)

        val htmlData = chapterList[this.chapterNumber].content.formatHtmlContent()
        val mimeType = "text/html; charset=UTF-8"
        val historyUrl = "about:blank"

        loadDataWithBaseURL(resourceLocation, htmlData.applyCssStyle(), mimeType, null, historyUrl)

        webViewClient = object : WebViewClient() {
            //TODO This callback for onPageFinished is not reliable. A delay is required because the TotalContentHeight is not loaded properly. Sometimes this gets called too early and the TotalContentHeight is incorrect resulting in wrong bookmark position.
            override fun onPageFinished(view: WebView, url: String) {
                GlobalScope.launch(Dispatchers.Main) {

                    //apply all javascript based styling here
                    applyMargin(Settings.MARGIN_SIZE)

                    delay(1000)
                    scrollToCurrentPosition()
                    epubReaderListener.onLoadPositionSuccess()
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                epubReaderListener.onLinkClicked(request.url.toString())
                return true
            }
        }
    }

    /**
     * Asks the page what is under a point, and answers with the link there, if any.
     *
     * The coordinates arrive in view pixels and css sees its own, hence the division by the
     * device pixel ratio; the point is inside the viewport already, so the scroll position does
     * not come into it. Walking up from the element caught allows a tap on the text inside a
     * link, which is what a tap on a link actually is.
     */
    fun findLinkAt(x: Float, y: Float, onResult: (String?) -> Unit) {
        val script = """
            (function() {
                var r = window.devicePixelRatio || 1;
                var e = document.elementFromPoint($x / r, $y / r);
                while (e) {
                    if (e.tagName && e.tagName.toUpperCase() === 'A' && e.getAttribute('href')) return e.getAttribute('href');
                    e = e.parentElement;
                }
                return null;
            })()
        """.trimIndent()

        try {
            evaluateJavascript(script) { value ->
                val href = value?.trim('"')?.takeIf { it.isNotEmpty() && it != "null" }
                onResult(href)
            }
        } catch (e: Exception) {
            Log.d("EpubReader", "Failed to look for a link: ${e.message}")
            onResult(null)
        }
    }

    /**
     * Follows a link inside the book, and says whether it went anywhere.
     *
     * A chapter is loaded into the web view on its own, so a link never resolves by itself: the
     * view intercepts every one of them and hands it here. Each chapter knows the file it came
     * from, so the target file is what a link is matched against -- the fragment after # is what
     * the browser would use to scroll inside the file, and a chapter starts at its beginning
     * anyway.
     *
     * Answers false for anything not in the book, a link to a website among others, which the
     * caller is then free to open elsewhere.
     */
    fun goToLink(url: String): Boolean {
        val target = url.substringBefore("#").substringBefore("?").decoded().substringAfterLast("/")
        if (target.isEmpty()) return false

        val index = chapterList.indexOfFirst { it.href.decoded().substringAfterLast("/").equals(target, ignoreCase = true) }
        if (index == -1) return false

        loadPosition(index, 0f)
        return true
    }

    private fun String.decoded() = try {
        java.net.URLDecoder.decode(this, "UTF-8")
    } catch (e: Exception) {
        this
    }

    fun goToNextPage() {
        if (!isLoading) {
            val pageHeight = getPageHeight()
            val totalHeight = getTotalContentHeight()
            if (totalHeight > this.scrollY + this.height) {
                isLoading = true
                progress = (this.scrollY + pageHeight).toFloat() / totalHeight
                pageNumber = (this.scrollY + pageHeight) / pageHeight
                //this.scrollTo(0, pageNumber * pageHeight);
                val anim = ObjectAnimator.ofInt(this, "scrollY", (pageNumber - 1) * pageHeight, pageNumber * pageHeight)
                anim.duration = SCROLL_DURATION.toLong()
                anim.start()
                epubReaderListener.onPageChangeListener(chapterNumber, pageNumber, this.getProgressStart(), this.getProgressEnd())
                isLoading = false
            } else {
                loadNextChapter()
            }
        }
    }

    fun goToPreviousPage() {
        if (!isLoading) {
            val pageHeight = getPageHeight()
            val totalHeight = getTotalContentHeight()
            //Log.d("epubPagePre", this.getScrollY() + "\t" + pageHeight);
            if (this.scrollY - pageHeight >= 0) {
                isLoading = true
                progress = (this.scrollY - pageHeight).toFloat() / totalHeight
                //Log.d("EpubReaderProgress", progress + " " + pageHeight + " " + this.getScrollY() + " " + TotalHeight);
                pageNumber = (this.scrollY - pageHeight) / pageHeight
                //this.scrollTo(0, ((int) (pageNumber * pageHeight)));
                val anim = ObjectAnimator.ofInt(this, "scrollY",
                        (pageNumber + 1) * pageHeight, pageNumber * pageHeight)
                anim.duration = SCROLL_DURATION.toLong()
                anim.start()
                epubReaderListener.onPageChangeListener(chapterNumber, pageNumber, this.getProgressStart(), this.getProgressEnd())
                isLoading = false
            } else if (this.scrollY > 0) {
                isLoading = true
                progress = 0f
                //Log.d("EpubReaderProgress", progress + " " + pageHeight + " " + this.getScrollY() + " " + TotalHeight);
                pageNumber = 0
                val anim = ObjectAnimator.ofInt(this, "scrollY", (pageNumber + 1) * pageHeight, pageNumber * pageHeight)
                anim.duration = SCROLL_DURATION.toLong()
                anim.start()
                epubReaderListener.onPageChangeListener(chapterNumber, pageNumber, this.getProgressStart(), this.getProgressEnd())
                isLoading = false
            } else {
                loadPreviousChapter()
            }
        }
    }

    private fun loadNextChapter() {
        if (chapterList.size > chapterNumber + 1 && !isLoading) {
            isLoading = true
            loadPosition(chapterNumber + 1, 0f)
            isLoading = false
        } else if (chapterList.size <= chapterNumber + 1) {
            epubReaderListener.onBookEndReached()
        }
    }

    private fun loadPreviousChapter() {
        if (chapterNumber - 1 >= 0 && !isLoading) {
            isLoading = true
            loadPosition(chapterNumber - 1, 1f)
            isLoading = false
        } else if (chapterNumber - 1 < 0) {
            epubReaderListener.onBookStartReached()
        }
    }

    fun applyMargin(marginSize: Int) {
        val margin = "\"" + marginSize + "px\""
        loadJavascript("document.body.style.margin=$margin;")
    }

    fun applyTextZoom(textZoom: Int) {
        settings.textZoom = textZoom
    }

    fun getCoverImage() = try {
        BitmapFactory.decodeStream(book.coverImage.inputStream)
    } catch (e: Exception) {
        null
    }

    fun getTotalContentHeight(): Int {
        return (this.contentHeight * resources.displayMetrics.density).toInt()
    }

    fun getPageHeight(): Int {
        return this.height - 50
    }

    fun getProgressStart(): Float {
        return progress
    }

    fun getProgressEnd(): Float {
        return if (getTotalContentHeight() <= 0)
            progress
        else if (progress + getPageHeight() / getTotalContentHeight() < 1)
            progress + getPageHeight().toFloat() / getTotalContentHeight().toFloat()
        else
            1f
    }

    fun scrollToCurrentPosition() {
        val pageHeight = getPageHeight()
        val scrollY = (getTotalContentHeight() * progress).toInt()
        pageNumber = scrollY / pageHeight

        val anim = ObjectAnimator.ofInt(this, "scrollY", pageNumber * pageHeight)
        anim.duration = 0
        anim.start()

        scrollTo(0, pageNumber * pageHeight)
        epubReaderListener.onPageChangeListener(this@EpubReaderViewImpl1_Content.chapterNumber, this@EpubReaderViewImpl1_Content.pageNumber, this@EpubReaderViewImpl1_Content.progress, this@EpubReaderViewImpl1_Content.getProgressEnd())
    }

    private fun downloadResource(directory: String) {
        //Log.d("epubResourcePath", directory);
        try {
            val rst = book.resources
            val clrst = rst.all
            val itr = clrst.iterator()
            while (itr.hasNext()) {
                val rs = itr.next()
                if (rs.mediaType === MediatypeService.JPG || rs.mediaType === MediatypeService.PNG || rs.mediaType === MediatypeService.GIF || rs.mediaType === MediatypeService.CSS) {
                    val oppath1 = resolveInside(File(directory), rs.href) ?: continue
                    //Log.d("EpubReaderRD", rs.getHref()+"\t"+oppath1.getAbsolutePath()+"\t"+rs.getSize());
                    val dir = File(oppath1.absolutePath.substring(0, oppath1.absolutePath.lastIndexOf("/")))
                    if (!dir.exists())
                        dir.mkdirs()
                    oppath1.createNewFile()
                    val fos1 = FileOutputStream(oppath1)
                    fos1.write(rs.data)
                    fos1.close()
                    //Log.d("EpubReaderFileE",oppath1.getAbsoluteFile()+" "+oppath1.exists());
                }
            }
        } catch (e: IOException) {
            e.printStackTrace()
            Log.e("error", e.message.orEmpty())
        }
    }

    private fun deleteFiles(file: File) {
        if (file.isDirectory) {
            val files = file.listFiles()   //All files and sub folders
            var x = 0
            while (files != null && x < files.size) {
                deleteFiles(files[x])
                x++
            }
            file.delete()
        } else
            file.delete()
    }

    override fun startActionMode(callback: android.view.ActionMode.Callback, ModeType: Int): android.view.ActionMode? {
        Log.d("startActionMode", "triggered")
        val parent = parent ?: return null
        actionModeCallback = SelectActionModeCallback()
        return parent.startActionModeForChild(this, actionModeCallback)
    }

    protected fun String.applyCssStyle(): String {
        val addBodyStart = !this.lowercase().contains("<body>")
        val addBodyEnd = !this.lowercase().contains("</body")
        val cssStyle = "<style type=\"text/css\">" +
                "@font-face {font-family: CustomFont;" + "src: url(\"" + Settings.FONT_PATH + "\")}" +
                "body {" +
                "font-family: CustomFont;" +
                "color: " + Settings.FONT_COLOR + ";" +
                "background-color:" + Settings.BACKGROUND_COLOR + ";" +
                "text-align: justify;" +
                "line-height: " + Settings.LINE_HEIGHT + "px}" +
                "</style>"
        return cssStyle + (if (addBodyStart) "<body>" else "") + this + if (addBodyEnd) "</body>" else ""
    }

    private fun loadJavascript(js: String) = evaluateJavascript("(function(){$js})()") {
        //result callback
    }

    private fun String.formatHtmlContent() = replace("href=\"http".toRegex(), "hreflink=\"http").replace("<a href=\"[^\"]*".toRegex(), "<a ").replace("hreflink=\"http".toRegex(), "href=\"http")

    private fun validate(chapterNumber: Int, chapterProgress: Float) {
        this.chapterNumber = chapterNumber
        this.progress = chapterProgress

        if (chapterList.isNotEmpty() && chapterNumber >= chapterList.size) this.chapterNumber = chapterList.size - 1
        if (chapterNumber < 0) this.chapterNumber = 0
        if (chapterProgress < 0f || chapterProgress > 1f) this.progress = 0f
    }

}
/**
 * Where a resource of the epub goes under [root], or null when its href climbs out of it.
 *
 * The href comes from the epub, so "../../shared_prefs/x" would otherwise write over the app's
 * own files.
 */
internal fun resolveInside(root: File, href: String): File? {
    val file = File(root, href)
    return if (file.canonicalPath.startsWith(root.canonicalPath + File.separator)) file else null
}

/** Every file of the spine in order, titled by the table of contents where it names one. */
internal fun spineChapters(book: Book): List<Chapter> {
    val titles = HashMap<String, String>()
    fun collect(references: List<TOCReference>) {
        for (reference in references) {
            val href = reference.resource?.href
            if (href != null && reference.title != null && !titles.containsKey(href)) titles[href] = reference.title
            collect(reference.children)
        }
    }
    collect(book.tableOfContents.tocReferences)
    return (0 until book.spine.size()).map { index ->
        val resource = book.spine.getResource(index)
        val content = try {
            resource.inputStream.bufferedReader().use { it.readLines().joinToString("") }
        } catch (e: Exception) {
            ""
        }
        Chapter(titles[resource.href] ?: resource.title ?: "${index + 1}", content, resource.href)
    }
}
