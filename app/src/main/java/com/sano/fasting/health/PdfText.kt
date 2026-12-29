package com.sano.fasting.health

import android.content.Context
import com.sano.fasting.domain.ReportLine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.StringWriter
import kotlin.math.abs

/** Reads the printed text of a PDF on the phone, line by line, keeping the columns apart. */
class PdfText(private val context: Context) {
    sealed interface Outcome {
        data class Text(val pages: List<List<ReportLine>>) : Outcome
        data object NeedsPassword : Outcome
        /** The pages are pictures, so there is no text to read. */
        data object Scanned : Outcome
        data object Unreadable : Outcome
    }

    fun read(bytes: ByteArray, password: String = ""): Outcome = try {
        PDFBoxResourceLoader.init(context)
        PDDocument.load(bytes, password, null, null, MemoryUsageSetting.setupMainMemoryOnly()).use { doc ->
            val pages = Lines().read(doc)
            if (pages.sumOf { p -> p.sumOf { it.text.length } } < 60) Outcome.Scanned else Outcome.Text(pages)
        }
    } catch (_: InvalidPasswordException) {
        Outcome.NeedsPassword
    } catch (_: Exception) {
        Outcome.Unreadable
    } catch (_: OutOfMemoryError) {
        Outcome.Unreadable
    }

    private class Lines : PDFTextStripper() {
        private val chars = mutableListOf<TextPosition>()
        private val pages = mutableListOf<List<ReportLine>>()

        fun read(doc: PDDocument): List<List<ReportLine>> {
            endPage = minOf(doc.numberOfPages, MAX_PAGES)
            writeText(doc, StringWriter())
            return pages
        }

        override fun processTextPosition(text: TextPosition) { if (!text.unicode.isNullOrBlank()) chars += text }

        // Called once a page's characters are in; the library's own idea of lines would merge the columns.
        override fun writePage() {
            val rows = mutableListOf<MutableList<TextPosition>>()
            chars.sortedBy { it.yDirAdj }.forEach { c ->
                val row = rows.lastOrNull { r -> abs(r.first().yDirAdj - c.yDirAdj) < maxOf(r.first().fontSizeInPt, c.fontSizeInPt) * 0.35f }
                if (row != null) row += c else rows += mutableListOf(c)
            }
            pages += rows.map(::line)
            chars.clear()
        }

        private fun line(row: List<TextPosition>): ReportLine {
            val cells = mutableListOf<StringBuilder>()
            var last: TextPosition? = null
            row.sortedBy { it.xDirAdj }.forEach { c ->
                val p = last
                val gap = if (p == null) Float.MAX_VALUE else c.xDirAdj - (p.xDirAdj + p.widthDirAdj)
                val size = c.fontSizeInPt.coerceAtLeast(4f)
                // Some reports print a letter twice to make it bold.
                if (p != null && p.unicode == c.unicode && abs(p.xDirAdj - c.xDirAdj) < size * 0.1f) return@forEach
                if (gap > size * 0.9f) cells += StringBuilder() else if (gap > size * 0.14f) cells.last().append(' ')
                cells.last().append(c.unicode)
                last = c
            }
            return ReportLine(cells.map { it.toString().trim() }.filter { it.isNotEmpty() })
        }
    }

    private companion object { const val MAX_PAGES = 80 }
}
