package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.CachedTest
import com.example.data.ExamPatterns
import com.example.data.QuestionItem
import java.io.File
import java.io.FileOutputStream

/**
 * Generates crisp printable Hindi & English Question Paper + Answer Key PDFs
 * using bundled full-weight Noto Sans Devanagari / Plus Jakarta Sans fonts.
 */
object PdfExportService {

    private const val PAGE_WIDTH = 595  // A4 pt
    private const val PAGE_HEIGHT = 842 // A4 pt
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 80)

    fun exportAndShare(
        context: Context,
        test: CachedTest,
        questions: List<QuestionItem>,
        includeAnswerKey: Boolean,
        isHindi: Boolean,
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val fontRes = if (isHindi) R.font.noto_sans_devanagari_regular else R.font.plus_jakarta_sans_regular
        val boldRes = if (isHindi) R.font.noto_sans_devanagari_bold else R.font.plus_jakarta_sans_bold
        val regularFace = ResourcesCompat.getFont(context, fontRes) ?: Typeface.SANS_SERIF
        val boldFace = ResourcesCompat.getFont(context, boldRes) ?: Typeface.DEFAULT_BOLD

        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFace
            textSize = 15f
            color = 0xFF1E1B4B.toInt()
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularFace
            textSize = 10f
            color = 0xFF475569.toInt()
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularFace
            textSize = 10.5f
            color = 0xFF0F172A.toInt()
        }
        val accentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFace
            textSize = 10f
            color = 0xFFB45309.toInt()
        }

        val pattern = ExamPatterns.byId(test.examPattern)
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN

        fun drawFooter(c: Canvas, num: Int) {
            c.drawText("MahaGyani by Lumopus  •  Page $num", MARGIN, PAGE_HEIGHT - 20f, subPaint)
        }

        fun newPage() {
            drawFooter(canvas, pageNum)
            doc.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            page = doc.startPage(pageInfo)
            canvas = page.canvas
            y = MARGIN
        }

        fun drawWrapped(text: String, paint: TextPaint, extraGap: Float = 6f) {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, CONTENT_WIDTH)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.15f)
                .build()
            if (y + layout.height > PAGE_HEIGHT - 44f) {
                newPage()
            }
            canvas.save()
            canvas.translate(MARGIN, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraGap
        }

        // Header
        drawWrapped("MahaGyani • ${test.title}", headingPaint, 4f)
        drawWrapped("${test.board} (${test.classLevel}) • ${test.subject} • ${questions.size} Qs • ${pattern.markingLabel} • ${pattern.durationMinutes} min", subPaint, 12f)

        // Questions
        questions.forEachIndexed { idx, q ->
            val vvi = if (q.repeatCount >= 2) " [VVI ×${q.repeatCount}]" else ""
            drawWrapped("Q${idx + 1}. ${q.questionText}$vvi", bodyPaint, 3f)
            if (q.options.isNotEmpty()) {
                val optsLine = q.options.mapIndexed { oi, opt -> "${'A' + oi}) $opt" }.joinToString("    ")
                drawWrapped("    $optsLine", subPaint, 8f)
            } else {
                drawWrapped("    (Subjective — write answer in 40–60 words)", subPaint, 10f)
            }
        }

        // Answer Key Page
        if (includeAnswerKey) {
            newPage()
            drawWrapped(if (isHindi) "उत्तर कुंजी (Answer Key)" else "Answer Key & Solutions", headingPaint, 8f)
            questions.forEachIndexed { idx, q ->
                val ansText = if (q.type == "objective") {
                    "Q${idx + 1}: ${q.correctOption}" + if (q.modelAnswer.isNotBlank()) " — ${q.modelAnswer}" else ""
                } else {
                    "Q${idx + 1}: ${q.modelAnswer.ifBlank { "Refer lecture explanation" }}"
                }
                drawWrapped(ansText, if (q.repeatCount >= 2) accentPaint else bodyPaint, 4f)
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeName = test.title.replace(Regex("[^A-Za-z0-9_-]+"), "_").take(36).ifBlank { "mahagyani_test" }
        val outFile = File(dir, "${safeName}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${test.title} — MahaGyani")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, if (isHindi) "PDF शेयर करें" else "Share Question Paper PDF"))
        outFile
    }
}
