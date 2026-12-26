package com.sqube.sthala.data.image

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.sqube.sthala.core.Settings
import com.sqube.sthala.core.StampText
import com.sqube.sthala.core.Template

/** Draws a stamp. The live preview and the saved photo use the same code, so they always match. */
class StampPainter(assets: AssetManager) {
    private val regular = font(assets, 450)
    private val bold = font(assets, 650)

    private fun font(assets: AssetManager, weight: Int): Typeface =
        Typeface.Builder(assets, "outfit.ttf").setFontVariationSettings("'wght' $weight").build() ?: Typeface.DEFAULT

    /** One piece of text at its place inside the stamp. */
    private class Block(val layout: StaticLayout, val x: Float, val y: Float)

    private fun lay(text: String, size: Float, width: Float, face: Typeface, colour: Int, lines: Int, centre: Boolean = false): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        paint.typeface = face
        paint.textSize = size
        paint.color = colour
        paint.fontFeatureSettings = "tnum"
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxOf(1, width.toInt()))
            .setAlignment(if (centre) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).setLineSpacing(0f, 1.06f).build()
    }

    fun draw(canvas: Canvas, width: Int, height: Int, text: StampText, s: Settings, logo: Bitmap?) {
        val u = minOf(width, height) / 100f * s.size.scale
        when (s.template) {
            Template.CARD -> card(canvas, width, height, text, s, logo, u)
            Template.PILL -> pill(canvas, width, height, text, s, logo, u)
            Template.CORNER -> corner(canvas, width, height, text, s, logo, u)
        }
    }

    private fun back(s: Settings) = ((s.dark * 255).toInt() shl 24) or 0x101114

    private fun card(c: Canvas, w: Int, h: Int, t: StampText, s: Settings, logo: Bitmap?, u: Float) {
        val margin = 2.5f * u
        val pad = 3f * u
        val full = minOf(w - 2 * margin, 125 * u)
        val logoSize = if (logo == null) 0f else 13 * u
        val left = pad + 1.2f * u
        val inner = full - left - pad
        val beside = inner - if (logo == null) 0f else logoSize + 2 * u
        val blocks = mutableListOf<Block>()
        var y = pad
        fun add(text: String, size: Float, face: Typeface, colour: Int, lines: Int, x: Float = left, room: Float = beside, gap: Float = 0.9f) {
            val l = lay(text, size * u, room, face, colour, lines)
            blocks += Block(l, x, y)
            y += l.height + gap * u
        }
        t.title?.let { add(it, 3.5f, bold, s.colour.toInt(), 1) }
        t.note?.let { add(it, 4.1f, bold, WHITE, 2) }
        t.address?.let { add(it, 3.1f, regular, SOFT, 3) }
        if (logo != null && blocks.isNotEmpty()) y = maxOf(y, pad + logoSize + 1.4f * u)
        if (blocks.isNotEmpty() && t.cells.isNotEmpty()) y += 0.8f * u
        // Two columns; a wide or last single cell takes the whole row.
        var i = 0
        while (i < t.cells.size) {
            val one = t.cells[i]
            val two = t.cells.getOrNull(i + 1)?.takeIf { !one.wide && !it.wide }
            val column = if (blocks.isEmpty()) beside else inner
            val half = (column - 2 * u) / 2
            val top = y
            var bottom = y
            for ((k, cell) in listOfNotNull(one, two).withIndex()) {
                y = top
                val room = if (two == null) column else half
                val x = left + k * (half + 2 * u)
                add(cell.label, 2.35f, regular, QUIET, 1, x, room, 0.15f)
                add(cell.value, 3.35f, bold, WHITE, 1, x, room, 1.1f)
                bottom = maxOf(bottom, y)
            }
            y = bottom
            i += if (two == null) 1 else 2
        }
        if (blocks.isEmpty() && logo == null) return
        val tall = maxOf(y - 1.1f * u, logoSize + pad) + pad
        val top = if (s.top) margin else h - margin - tall
        val box = RectF(margin, top, margin + full, top + tall)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = back(s)
        c.drawRoundRect(box, 2.6f * u, 2.6f * u, paint)
        paint.color = s.colour.toInt()
        c.drawRoundRect(RectF(margin + 1.6f * u, top + pad, margin + 2.3f * u, top + tall - pad), u, u, paint)
        logo?.let { picture(c, it, RectF(box.right - pad - logoSize, top + pad, box.right - pad, top + pad + logoSize)) }
        paint(c, blocks, margin, top)
    }

    private fun pill(c: Canvas, w: Int, h: Int, t: StampText, s: Settings, logo: Bitmap?, u: Float) {
        val margin = 2.5f * u
        val pad = 2.2f * u
        val most = minOf(w - 2 * margin, 150 * u)
        val logoSize = if (logo == null) 0f else 9 * u
        val room = most - 4 * pad - if (logo == null) 0f else logoSize + 2 * u
        val lines = buildList {
            listOfNotNull(t.title, t.note).joinToString(" · ").ifEmpty { null }?.let { add(lay(it, 3.6f * u, room, bold, s.colour.toInt(), 1, true)) }
            t.address?.let { add(lay(it, 2.8f * u, room, regular, SOFT, 2, true)) }
            t.cells.joinToString("  ·  ") { it.value.replace(' ', '\u00A0') }.ifEmpty { null }?.let { add(lay(it, 3f * u, room, bold, WHITE, 3, true)) }
        }
        if (lines.isEmpty() && logo == null) return
        val wide = lines.maxOfOrNull { l -> (0 until l.lineCount).maxOf { l.getLineWidth(it) } } ?: 0f
        val tall = maxOf(lines.sumOf { it.height } + (lines.size - 1).coerceAtLeast(0) * 0.7f * u, logoSize) + 2 * pad
        val full = minOf(most, wide + 4 * pad + if (logo == null) 0f else logoSize + 2 * u)
        val x = (w - full) / 2
        val top = if (s.top) margin else h - margin - tall
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = back(s)
        c.drawRoundRect(RectF(x, top, x + full, top + tall), minOf(tall / 2, 5 * u), minOf(tall / 2, 5 * u), paint)
        var start = x + 2 * pad
        logo?.let {
            picture(c, it, RectF(start, top + (tall - logoSize) / 2, start + logoSize, top + (tall + logoSize) / 2))
            start += logoSize + 2 * u
        }
        var y = pad
        paint(c, lines.map { l -> Block(l, (wide - l.width) / 2, y).also { y += l.height + 0.7f * u } }, start, top)
    }

    private fun corner(c: Canvas, w: Int, h: Int, t: StampText, s: Settings, logo: Bitmap?, u: Float) {
        val margin = 3 * u
        val room = w - 2 * margin
        val logoSize = if (logo == null) 0f else 12 * u
        val lines = buildList {
            t.title?.let { add(lay(it, 3.6f * u, room, bold, s.colour.toInt(), 1)) }
            t.note?.let { add(lay(it, 3.9f * u, room, bold, WHITE, 2)) }
            t.address?.let { add(lay(it, 3.1f * u, room, bold, WHITE, 3)) }
            t.cells.forEach { add(lay(if (it.label in NAMED) "${it.label} ${it.value}" else it.value, 3.2f * u, room, bold, WHITE, 1)) }
        }
        val tall = lines.sumOf { it.height } + lines.size * 0.5f * u + if (logo == null) 0f else logoSize + u
        val top = if (s.top) margin else h - margin - tall
        var y = 0f
        logo?.let {
            picture(c, it, RectF(margin, top, margin + logoSize, top + logoSize))
            y = logoSize + u
        }
        val blocks = lines.map { l -> Block(l, 0f, y).also { y += l.height + 0.5f * u } }
        // A dark edge keeps the letters readable on any background.
        for (b in blocks) {
            val p = b.layout.paint
            val colour = p.color
            p.style = Paint.Style.STROKE
            p.strokeWidth = 0.5f * u
            p.strokeJoin = Paint.Join.ROUND
            p.color = 0xCC000000.toInt()
            paint(c, listOf(b), margin, top)
            p.style = Paint.Style.FILL
            p.color = colour
        }
        paint(c, blocks, margin, top)
    }

    private fun paint(c: Canvas, blocks: List<Block>, x: Float, y: Float) = blocks.forEach {
        c.save()
        c.translate(x + it.x, y + it.y)
        it.layout.draw(c)
        c.restore()
    }

    private fun picture(c: Canvas, logo: Bitmap, box: RectF) {
        val k = minOf(box.width() / logo.width, box.height() / logo.height)
        val w = logo.width * k
        val h = logo.height * k
        c.drawBitmap(logo, null, RectF(box.centerX() - w / 2, box.centerY() - h / 2, box.centerX() + w / 2, box.centerY() + h / 2), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()
        const val SOFT = 0xFFE4E4E8.toInt()
        const val QUIET = 0xFFB9BAC1.toInt()
        val NAMED = setOf("DIGIPIN", "Plus Code", "Facing", "Accuracy", "Location age")
    }
}
