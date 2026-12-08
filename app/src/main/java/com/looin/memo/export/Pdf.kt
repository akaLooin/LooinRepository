package com.looin.memo.export

import com.looin.memo.data.shiftSpans
import com.looin.memo.data.SizeSpan
import com.looin.memo.data.parseStyled
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import com.looin.memo.data.normalizeSpans
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.looin.memo.data.Attachments
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.listNumbers
import java.io.OutputStream

/** A4 PDF를 휴대폰에서 직접 그린다. 긴 문단과 표는 페이지를 넘어가며 이어진다. */
class PdfWriter(private val ctx: Context) {
    private val pageW = 595 // A4, 포인트
    private val pageH = 842
    private val margin = 56f
    private val contentW = pageW - 2 * margin
    private val bottom get() = pageH - margin

    private lateinit var doc: PdfDocument
    private var page: PdfDocument.Page? = null
    private var pageNo = 0
    private var y = margin

    private fun paint(size: Float, bold: Boolean = false, color: Int = INK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private val body = paint(11f)
    private val muted = paint(11f, color = MUTED)
    private val mono = paint(9.5f).apply { typeface = Typeface.MONOSPACE }
    private val done = paint(11f, color = MUTED).apply { isStrikeThruText = true }
    private val cell = paint(9.5f)
    private val cellHead = paint(9.5f, bold = true)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE; strokeWidth = 0.8f; style = Paint.Style.STROKE }
    private val fill = Paint().apply { color = HEAD_FILL; style = Paint.Style.FILL }

    fun write(out: OutputStream, title: String, blocks: List<Block>) {
        doc = PdfDocument()
        try {
            newPage()
            if (title.isNotBlank()) text(title.trim(), paint(20f, bold = true), after = 14f)
            val numbers = listNumbers(blocks)
            blocks.forEachIndexed { i, b -> block(b, numbers[i]) }
            finishPage()
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun block(b: Block, number: Int) {
        when (b.type) {
            BlockType.Paragraph -> text(sized(b), body)
            BlockType.H1 -> text(sized(b), paint(17f, bold = true), before = 10f, after = 6f)
            BlockType.H2 -> text(sized(b), paint(14.5f, bold = true), before = 8f, after = 5f)
            BlockType.H3 -> text(sized(b), paint(12.5f, bold = true), before = 6f, after = 4f)
            BlockType.Quote -> text(sized(b), muted, x = margin + 14f) { c, _, top, h ->
                c.drawRect(margin, top, margin + 3f, top + h, fill.apply { color = LINE })
                fill.color = HEAD_FILL
            }
            BlockType.Callout -> {
                y += 3f
                text(sized("💡 " + b.text, shiftSpans(b.sizes, 3)), body, x = margin + 10f, after = 7f) { c, _, top, h ->
                    c.drawRect(margin, top, margin + contentW, top + h, fill.apply { color = HEAD_FILL })
                }
            }
            BlockType.Code -> {
                y += 3f
                text(b.text, mono, x = margin + 10f, after = 7f) { c, _, top, h ->
                    c.drawRect(margin, top, margin + contentW, top + h, fill.apply { color = HEAD_FILL })
                }
            }
            BlockType.Bullet, BlockType.Numbered, BlockType.Todo -> {
                val x = margin + 16f * b.indent
                val p = if (b.type == BlockType.Todo && b.checked) done else body
                text(sized(b), p, x = x + 18f) { c, i, top, h ->
                    if (i != 0) return@text
                    val base = top + h * 0.72f
                    when (b.type) {
                        BlockType.Bullet -> c.drawText("•", x + 2f, base, body)
                        BlockType.Numbered -> c.drawText("$number.", x, base, body)
                        else -> checkbox(c, x, base - 8.5f, b.checked)
                    }
                }
            }
            BlockType.Divider -> {
                ensure(14f)
                page!!.canvas.drawLine(margin, y + 7f, margin + contentW, y + 7f, line)
                y += 14f
            }
            BlockType.Table -> table(b.rows)
            BlockType.Image -> image(b)
            BlockType.File -> text("[첨부 파일: ${b.text}]", muted)
        }
    }

    /** 줄 단위로 그려서 페이지 끝에서 자연스럽게 다음 장으로 넘어간다. */
    /** 단어별 크기를 문서 본문 크기에 맞춰 줄인 글. */
    private fun sized(b: Block): CharSequence = sized(b.text, b.sizes)

    private fun sized(text: String, sizes: List<SizeSpan>): CharSequence {
        if (sizes.isEmpty()) return text
        return SpannableString(text).apply {
            normalizeSpans(sizes, text.length).forEach { s ->
                setSpan(AbsoluteSizeSpan(Math.round(s.size * BODY_PT / APP_BODY_PT)), s.start, s.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    private fun text(
        s: CharSequence,
        p: TextPaint,
        x: Float = margin,
        before: Float = 0f,
        after: Float = 4f,
        decorate: (Canvas, Int, Float, Float) -> Unit = { _, _, _, _ -> },
    ) {
        y += before
        val width = (margin + contentW - x).toInt().coerceAtLeast(40)
        val l = layout(if (s.isEmpty()) " " else s, p, width)
        for (i in 0 until l.lineCount) {
            val top = l.getLineTop(i).toFloat()
            val h = l.getLineBottom(i) - top
            ensure(h)
            val c = page!!.canvas
            decorate(c, i, y, h)
            c.save()
            c.translate(x, y - top)
            c.clipRect(0f, top, width.toFloat(), top + h)
            l.draw(c)
            c.restore()
            y += h
        }
        y += after
    }

    private fun layout(s: CharSequence, p: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(s, 0, s.length, p, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.3f)
            .setIncludePad(false)
            .build()

    private fun checkbox(c: Canvas, x: Float, top: Float, checked: Boolean) {
        val r = RectF(x, top, x + 9f, top + 9f)
        if (checked) c.drawRoundRect(r, 1.5f, 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ACCENT })
        c.drawRoundRect(r, 1.5f, 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (checked) INK else MUTED; style = Paint.Style.STROKE; strokeWidth = 0.9f })
        if (checked) {
            val path = Path().apply { moveTo(x + 2f, top + 4.7f); lineTo(x + 3.9f, top + 6.6f); lineTo(x + 7.2f, top + 2.6f) }
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.2f })
        }
    }

    private fun table(rows: List<List<String>>) {
        if (rows.isEmpty() || rows[0].isEmpty()) return
        val cols = rows[0].size
        val colW = contentW / cols
        val pad = 5f
        y += 4f
        rows.forEachIndexed { r, cells ->
            val p = if (r == 0) cellHead else cell
            val ls = cells.map { raw ->
                val (t, sz) = parseStyled(raw)
                layout(if (t.isEmpty()) " " else sized(t, sz), p, (colW - 2 * pad).toInt().coerceAtLeast(10))
            }
            val h = (ls.maxOf { it.height } + 2 * pad).coerceAtMost(bottom - margin)
            ensure(h)
            val c = page!!.canvas
            if (r == 0) c.drawRect(margin, y, margin + contentW, y + h, fill)
            ls.forEachIndexed { i, l ->
                val left = margin + i * colW
                c.save()
                c.translate(left + pad, y + pad)
                c.clipRect(0f, 0f, colW - 2 * pad, h - 2 * pad)
                l.draw(c)
                c.restore()
                c.drawRect(left, y, left + colW, y + h, line)
            }
            y += h
        }
        y += 8f
    }

    private fun image(b: Block) {
        val bmp = Attachments.loadBitmap(ctx, b.ref, 1400) ?: return text("[이미지: ${b.text}]", muted)
        var w = contentW
        var h = w * bmp.height / bmp.width
        val maxH = bottom - margin
        if (h > maxH) {
            h = maxH
            w = h * bmp.width / bmp.height
        }
        ensure(h)
        page!!.canvas.drawBitmap(bmp, null, RectF(margin, y, margin + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
        y += h + 8f
    }

    private fun ensure(h: Float) {
        if (y + h > bottom && y > margin) newPage()
    }

    private fun newPage() {
        finishPage()
        pageNo++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        y = margin
    }

    private fun finishPage() {
        val p = page ?: return
        val num = paint(8.5f, color = MUTED)
        val label = "$pageNo"
        p.canvas.drawText(label, (pageW - num.measureText(label)) / 2, pageH - 28f, num)
        doc.finishPage(p)
        page = null
    }

    private companion object {
        val INK = Color.rgb(0x11, 0x11, 0x11)
        val MUTED = Color.rgb(0x5F, 0x5F, 0x5F)
        val LINE = Color.rgb(0xC8, 0xC8, 0xC4)
        val HEAD_FILL = Color.rgb(0xF2, 0xF2, 0xF0)
        val ACCENT = Color.rgb(0x00, 0xFF, 0x7F)
    }
}
