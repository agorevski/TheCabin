package dev.thecabin.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Hand-built vector illustrations for each stage of The Cabin.
 *
 * Scenes are authored in a virtual space that is always 1000 units tall; the virtual width
 * follows the view's aspect ratio, so portrait and landscape framings both fill the view while
 * the focal subject stays centred. The rendered scene is cached in a bitmap and only rebuilt when
 * the stage or the view size changes – there is no animation loop.
 */
class SceneView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var stage: Int = 0
        set(value) {
            val clamped = value.coerceIn(0, 3)
            if (field == clamped) return
            field = clamped
            contentDescription = describe(clamped)
            cacheValid = false
            invalidate()
        }

    private var fuel = ""
    private var dial = 0f
    private var shutters = 0

    fun show(game: CabinGame) {
        stage = game.stage
        if (fuel == game.fuelOrder && dial == game.dialPosition && shutters == game.openShutters) return
        fuel = game.fuelOrder
        dial = game.dialPosition
        shutters = game.openShutters
        cacheValid = false
        invalidate()
    }

    private var cache: Bitmap? = null
    private var cacheValid = false

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    /** Virtual width of the current render (height is always [H]). */
    private var vw = H

    init {
        contentDescription = describe(0)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val hSize = MeasureSpec.getSize(heightMeasureSpec)
        val desired = (w * 0.56f).toInt()
        val h = when (hMode) {
            MeasureSpec.EXACTLY -> hSize
            MeasureSpec.AT_MOST -> min(desired, hSize)
            else -> desired
        }
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        releaseCache()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        releaseCache()
    }

    private fun releaseCache() {
        cache?.recycle()
        cache = null
        cacheValid = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return
        var bmp = cache
        if (bmp == null) {
            bmp = try {
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            } catch (_: OutOfMemoryError) {
                null
            }
            cache = bmp
            cacheValid = false
        }
        if (bmp == null) {
            render(canvas, w, h)
            return
        }
        if (!cacheValid) {
            bmp.eraseColor(0)
            render(Canvas(bmp), w, h)
            cacheValid = true
        }
        canvas.drawBitmap(bmp, 0f, 0f, null)
    }

    private fun render(canvas: Canvas, w: Int, h: Int) {
        val s = h / H
        vw = w / s
        canvas.save()
        canvas.clipRect(0, 0, w, h)
        canvas.scale(s, s)
        when (stage) {
            0 -> drawHearth(canvas)
            1 -> drawRadio(canvas)
            2 -> drawBeacon(canvas)
            else -> drawDawn(canvas)
        }
        vignette(canvas, if (stage == 3) 0x55000000 else 0xAA000000.toInt())
        canvas.restore()
        fill.shader = null
    }

    private fun describe(stage: Int): String = when (stage) {
        0 -> "A cold stone hearth beneath a candlelit mantel."
        1 -> "An old shortwave radio glowing on a desk beside a lamp and a pinned map."
        2 -> "An unlit lookout tower on a snowy ridge beneath the northern lights."
        else -> "Dawn breaks over the mountains; smoke rises from the cabin chimney."
    }

    // ---------------------------------------------------------------- Stage 0: hearth

    private fun drawHearth(c: Canvas) {
        val cx = vw / 2f
        val rnd = Random(11)

        // Plank wall
        linear(0f, 0f, 0f, FLOOR, 0xFF2A1810, 0xFF4A2C1A)
        c.drawRect(0f, 0f, vw, FLOOR, fill)
        fill.shader = null
        var x = -rnd.nextFloat() * 40f
        while (x < vw) {
            val pw = 62f + rnd.nextFloat() * 22f
            fill.color = argb(rnd.nextInt(10, 34), 255, 200, 150)
            c.drawRect(x + 3f, 0f, x + pw - 3f, FLOOR, fill)
            stroke.color = 0x66140A05
            stroke.strokeWidth = 4f
            c.drawLine(x, 0f, x, FLOOR, stroke)
            fill.color = 0x40140A05
            c.drawCircle(x + pw / 2f, 120f + rnd.nextFloat() * 40f, 3f, fill)
            c.drawCircle(x + pw / 2f, 700f + rnd.nextFloat() * 40f, 3f, fill)
            x += pw
        }
        // Ceiling beam
        linear(0f, 0f, 0f, 70f, 0xFF1A0E08, 0xFF3A2214)
        c.drawRect(0f, 0f, vw, 70f, fill)
        fill.shader = null

        drawFloor(c, rnd)

        val side = (vw - 600f) / 2f
        if (side > 200f) {
            val ww = min(side * 0.62f, 300f)
            nightWindow(c, (cx - 300f) / 2f, 380f, ww, ww * 1.25f)
            armchair(c, cx + 300f + side / 2f, min(side * 0.8f, 340f))
        } else {
            logPile(c, cx + 255f, 0.8f)
        }
        if (side > 380f) {
            logPile(c, cx + 300f + 40f, 0.7f)
            shelf(c, cx + 300f + side / 2f, 220f)
        }

        radial(cx - 218f, 372f, H * 0.6f, 0x55FFD595, 0x00FFD595)
        c.drawRect(0f, 0f, vw, H, fill)
        fill.shader = null

        fireplace(c, cx)

        // Rug
        val rx = min(vw * 0.42f, 430f)
        rect.set(cx - rx, 880f, cx + rx, 990f)
        fill.color = 0xFF6E1E1A.toInt()
        c.drawOval(rect, fill)
        stroke.strokeWidth = 8f
        for ((i, col) in listOf(0xFFC9A04A, 0xFF2E4A5A, 0xFFC9A04A).withIndex()) {
            stroke.color = col.toInt()
            val inset = 18f + i * 16f
            rect.set(cx - rx + inset, 880f + inset * 0.27f, cx + rx - inset, 990f - inset * 0.27f)
            c.drawOval(rect, stroke)
        }
    }

    private fun drawFloor(c: Canvas, rnd: Random) {
        linear(0f, FLOOR, 0f, H, 0xFF3B2214, 0xFF1C0F08)
        c.drawRect(0f, FLOOR, vw, H, fill)
        fill.shader = null
        stroke.color = 0x55100804
        stroke.strokeWidth = 3f
        var y = FLOOR + 18f
        var gap = 18f
        while (y < H) {
            c.drawLine(0f, y, vw, y, stroke)
            gap *= 1.25f
            y += gap
        }
        val cx = vw / 2f
        var i = -12
        while (i <= 12) {
            val top = cx + i * 70f
            c.drawLine(top, FLOOR, cx + i * 70f * 2.2f + rnd.nextFloat() * 6f, H, stroke)
            i++
        }
        fill.color = 0xFF140A05.toInt()
        c.drawRect(0f, FLOOR - 10f, vw, FLOOR + 4f, fill)
    }

    private fun fireplace(c: Canvas, cx: Float) {
        val rnd = Random(5)
        val left = cx - 240f
        val right = cx + 240f
        // Chimney breast of fieldstones
        linear(0f, 70f, 0f, FLOOR, 0xFF5C5650, 0xFF433D38)
        c.drawRect(left, 70f, right, FLOOR, fill)
        fill.shader = null
        var row = 0
        var y = 74f
        while (y < FLOOR) {
            val sh = 42f + rnd.nextFloat() * 14f
            var sx = left + if (row % 2 == 0) 0f else -30f
            while (sx < right) {
                val sw = 58f + rnd.nextFloat() * 36f
                val l = max(sx + 3f, left + 3f)
                val r = min(sx + sw - 3f, right - 3f)
                if (r - l > 12f) {
                    val g = rnd.nextInt(88, 132)
                    fill.color = argb(255, g + 8, g, g - 8)
                    rect.set(l, y + 3f, r, min(y + sh - 3f, FLOOR))
                    c.drawRoundRect(rect, 14f, 14f, fill)
                    fill.color = 0x26FFFFFF
                    rect.set(l + 4f, y + 5f, r - 6f, y + 14f)
                    c.drawRoundRect(rect, 6f, 6f, fill)
                }
                sx += sw
            }
            y += sh
            row++
        }
        // Firelight on the stones
        radial(cx, 700f, 330f, 0x77FFA040, 0x00FFA040)
        c.drawRect(left, 70f, right, FLOOR, fill)
        fill.shader = null

        // Mantel
        linear(0f, 455f, 0f, 500f, 0xFF7A4A28, 0xFF3E2210)
        rect.set(cx - 300f, 455f, cx + 300f, 500f)
        c.drawRoundRect(rect, 6f, 6f, fill)
        fill.shader = null
        fill.color = 0xFF2A160A.toInt()
        c.drawRect(cx - 270f, 500f, cx - 250f, 530f, fill)
        c.drawRect(cx + 250f, 500f, cx + 270f, 530f, fill)
        mantelObjects(c, cx)

        // Firebox opening
        path.reset()
        path.moveTo(cx - 140f, FLOOR)
        path.lineTo(cx - 140f, 640f)
        path.quadTo(cx, 540f, cx + 140f, 640f)
        path.lineTo(cx + 140f, FLOOR)
        path.close()
        fill.color = 0xFF2E2A27.toInt()
        c.save()
        c.translate(0f, 0f)
        stroke.color = 0xFF2E2A27.toInt()
        stroke.strokeWidth = 26f
        c.drawPath(path, stroke)
        c.restore()
        linear(0f, 580f, 0f, FLOOR, 0xFF0A0605, 0xFF2A1208)
        c.drawPath(path, fill)
        fill.shader = null

        fuel.forEachIndexed { index, piece ->
            val y = 806f - index * 22f
            val h = when (piece) { 'B' -> 8f; 'K' -> 14f; else -> 30f }
            fill.color = when (piece) { 'B' -> 0xFFDBCBB6; 'K' -> 0xFFAC805E; else -> 0xFF76513F }.toInt()
            rect.set(cx - 86f, y - h, cx + 86f, y)
            c.drawRoundRect(rect, h / 3, h / 3, fill)
        }

        // Hearth slab
        linear(0f, FLOOR, 0f, FLOOR + 34f, 0xFF6A625A, 0xFF3E3832)
        rect.set(cx - 300f, FLOOR - 6f, cx + 300f, FLOOR + 30f)
        c.drawRoundRect(rect, 6f, 6f, fill)
        fill.shader = null
    }


    private fun mantelObjects(c: Canvas, cx: Float) {
        // Candle
        fill.color = 0xFFE9DCC0.toInt()
        rect.set(cx - 230f, 385f, cx - 206f, 455f); c.drawRoundRect(rect, 4f, 4f, fill)
        radial(cx - 218f, 372f, 46f, 0x88FFD27A, 0x00FFD27A)
        c.drawCircle(cx - 218f, 372f, 46f, fill)
        fill.shader = null
        fill.color = 0xFFFFC45A.toInt()
        rect.set(cx - 225f, 358f, cx - 211f, 384f); c.drawOval(rect, fill)
        // Framed photograph
        fill.color = 0xFF2C1A0E.toInt()
        rect.set(cx - 70f, 345f, cx + 40f, 455f); c.drawRect(rect, fill)
        linear(0f, 358f, 0f, 442f, 0xFFB9A27A, 0xFF7C6A4E)
        rect.set(cx - 58f, 358f, cx + 28f, 442f); c.drawRect(rect, fill)
        fill.shader = null
        fill.color = 0xFF4E4232.toInt()
        path.reset()
        path.moveTo(cx - 58f, 442f); path.lineTo(cx - 30f, 395f); path.lineTo(cx - 10f, 420f)
        path.lineTo(cx + 8f, 385f); path.lineTo(cx + 28f, 442f); path.close()
        c.drawPath(path, fill)
        // Brass key
        stroke.color = 0xFFD7B04A.toInt(); stroke.strokeWidth = 6f
        c.drawCircle(cx + 110f, 440f, 11f, stroke)
        c.drawLine(cx + 121f, 440f, cx + 170f, 440f, stroke)
        c.drawLine(cx + 160f, 440f, cx + 160f, 452f, stroke)
        c.drawLine(cx + 150f, 440f, cx + 150f, 450f, stroke)
        // Stoneware jug
        linear(cx + 200f, 0f, cx + 260f, 0f, 0xFF8C6E52, 0xFF4E3A2A)
        path.reset()
        path.moveTo(cx + 212f, 455f); path.cubicTo(cx + 196f, 420f, cx + 206f, 390f, cx + 222f, 380f)
        path.lineTo(cx + 222f, 362f); path.lineTo(cx + 240f, 362f); path.lineTo(cx + 240f, 380f)
        path.cubicTo(cx + 258f, 390f, cx + 266f, 420f, cx + 250f, 455f); path.close()
        c.drawPath(path, fill)
        fill.shader = null
    }

    private fun nightWindow(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val l = x - w / 2f
        val t = y - h / 2f
        fill.color = 0xFF24140A.toInt()
        rect.set(l - 18f, t - 18f, l + w + 18f, t + h + 18f); c.drawRect(rect, fill)
        linear(0f, t, 0f, t + h, 0xFF0B1430, 0xFF2A3A66)
        rect.set(l, t, l + w, t + h); c.drawRect(rect, fill)
        fill.shader = null
        c.save()
        c.clipRect(rect)
        fill.color = 0xFFF2EED8.toInt()
        c.drawCircle(l + w * 0.7f, t + h * 0.22f, w * 0.09f, fill)
        radial(l + w * 0.7f, t + h * 0.22f, w * 0.3f, 0x44F2EED8, 0x00F2EED8)
        c.drawCircle(l + w * 0.7f, t + h * 0.22f, w * 0.3f, fill)
        fill.shader = null
        fill.color = 0xFF101830.toInt()
        path.reset(); path.moveTo(l, t + h)
        path.lineTo(l, t + h * 0.72f)
        path.lineTo(l + w * 0.3f, t + h * 0.55f); path.lineTo(l + w * 0.55f, t + h * 0.7f)
        path.lineTo(l + w * 0.8f, t + h * 0.5f); path.lineTo(l + w, t + h * 0.66f); path.lineTo(l + w, t + h); path.close()
        c.drawPath(path, fill)
        val r = Random(21)
        repeat(26) {
            fill.color = argb(r.nextInt(120, 230), 255, 255, 255)
            c.drawCircle(l + r.nextFloat() * w, t + r.nextFloat() * h, 1.5f + r.nextFloat() * 2.5f, fill)
        }
        fill.color = 0xDDE8EEF6.toInt()
        rect.set(l, t + h - 22f, l + w, t + h); c.drawRect(rect, fill)
        c.restore()
        fill.color = 0xFF24140A.toInt()
        c.drawRect(x - 7f, t, x + 7f, t + h, fill)
        c.drawRect(l, y - 7f, l + w, y + 7f, fill)
        fill.color = 0xFF3A2414.toInt()
        rect.set(l - 30f, t + h + 14f, l + w + 30f, t + h + 34f); c.drawRect(rect, fill)
    }

    private fun armchair(c: Canvas, x: Float, w: Float) {
        val base = FLOOR + 70f
        val h = w * 1.05f
        fill.color = 0xFF1A0E08.toInt()
        c.drawRect(x - w * 0.38f, base - 20f, x - w * 0.32f, base + 10f, fill)
        c.drawRect(x + w * 0.32f, base - 20f, x + w * 0.38f, base + 10f, fill)
        linear(0f, base - h, 0f, base, 0xFF6A2E22, 0xFF3A1610)
        rect.set(x - w * 0.36f, base - h, x + w * 0.36f, base - h * 0.3f); c.drawRoundRect(rect, w * 0.12f, w * 0.12f, fill)
        rect.set(x - w * 0.42f, base - h * 0.4f, x + w * 0.42f, base - 16f); c.drawRoundRect(rect, 22f, 22f, fill)
        rect.set(x - w * 0.5f, base - h * 0.55f, x - w * 0.34f, base - 16f); c.drawRoundRect(rect, 24f, 24f, fill)
        rect.set(x + w * 0.34f, base - h * 0.55f, x + w * 0.5f, base - 16f); c.drawRoundRect(rect, 24f, 24f, fill)
        fill.shader = null
        // Folded blanket
        fill.color = 0xFF3E5A4A.toInt()
        rect.set(x - w * 0.3f, base - h * 0.42f, x + w * 0.1f, base - h * 0.3f); c.drawRoundRect(rect, 10f, 10f, fill)
        stroke.color = 0xFFC9A04A.toInt(); stroke.strokeWidth = 4f
        c.drawLine(x - w * 0.3f + 10f, base - h * 0.36f, x + w * 0.1f - 10f, base - h * 0.36f, stroke)
    }

    private fun logPile(c: Canvas, x: Float, scale: Float) {
        val r = 26f * scale
        val base = FLOOR + 40f
        val rows = intArrayOf(3, 2, 1)
        for ((ri, n) in rows.withIndex()) {
            for (i in 0 until n) {
                val lx = x + (i - (n - 1) / 2f) * r * 2.1f
                val ly = base - r - ri * r * 1.8f
                fill.color = 0xFF5A3418.toInt(); c.drawCircle(lx, ly, r, fill)
                fill.color = 0xFFC79A62.toInt(); c.drawCircle(lx, ly, r * 0.78f, fill)
                stroke.color = 0x885A3418.toInt(); stroke.strokeWidth = 2f
                c.drawCircle(lx, ly, r * 0.48f, stroke)
                c.drawCircle(lx, ly, r * 0.2f, stroke)
            }
        }
    }

    private fun shelf(c: Canvas, x: Float, y: Float) {
        fill.color = 0xFF3A2214.toInt()
        c.drawRect(x - 130f, y + 60f, x + 130f, y + 74f, fill)
        val cols = longArrayOf(0xFF6E2A20, 0xFF2E4A5A, 0xFF5C5A2A, 0xFF7A5A30, 0xFF3A3050)
        var bx = x - 120f
        val r = Random(8)
        var i = 0
        while (bx < x + 60f) {
            val bw = 16f + r.nextFloat() * 12f
            val bh = 44f + r.nextFloat() * 16f
            fill.color = cols[i % cols.size].toInt()
            c.drawRect(bx, y + 60f - bh, bx + bw, y + 60f, fill)
            bx += bw + 2f; i++
        }
        // Oil lantern
        fill.color = 0xFF222222.toInt()
        c.drawRect(x + 80f, y + 8f, x + 112f, y + 60f, fill)
        fill.color = 0xFFFFC45A.toInt()
        c.drawRect(x + 86f, y + 16f, x + 106f, y + 52f, fill)
    }

    // ---------------------------------------------------------------- Stage 1: radio

    private fun drawRadio(c: Canvas) {
        val cx = vw / 2f
        val desk = 720f

        // Wallpaper
        linear(0f, 0f, 0f, desk, 0xFF16302E, 0xFF22403A)
        c.drawRect(0f, 0f, vw, desk, fill)
        fill.shader = null
        var x = 0f
        while (x < vw) {
            fill.color = 0x14FFFFFF
            c.drawRect(x, 0f, x + 10f, desk, fill)
            fill.color = 0x0EFFE0A0
            var y = 40f
            while (y < desk) {
                c.drawCircle(x + 30f, y, 4f, fill); y += 80f
            }
            x += 60f
        }
        fill.color = 0xFF2A1A10.toInt()
        c.drawRect(0f, desk - 120f, vw, desk - 108f, fill)

        val side = (vw - 560f) / 2f
        if (side > 180f) {
            pinnedMap(c, (cx - 280f) / 2f, 300f, min(side * 0.78f, 300f))
            val ww = min(side * 0.6f, 260f)
            nightWindow(c, cx + 280f + side / 2f, 300f, ww, ww * 1.2f)
        } else {
            pinnedMap(c, cx - 150f, 150f, 200f)
        }

        // Lamp light pool on wall
        val lampX = if (side > 120f) cx - 420f else cx - 400f
        radial(lampX, desk - 40f, 520f, 0x66FFD58A, 0x00FFD58A)
        c.drawRect(0f, 0f, vw, H, fill)
        fill.shader = null

        // Desk
        linear(0f, desk, 0f, desk + 40f, 0xFF7A4A26, 0xFF4E2C14)
        c.drawRect(0f, desk, vw, desk + 40f, fill)
        linear(0f, desk + 40f, 0f, H, 0xFF3A2010, 0xFF1A0E06)
        c.drawRect(0f, desk + 40f, vw, H, fill)
        fill.shader = null
        stroke.color = 0x33FFD9A0; stroke.strokeWidth = 3f
        c.drawLine(0f, desk + 2f, vw, desk + 2f, stroke)
        stroke.color = 0x44000000; stroke.strokeWidth = 4f
        c.drawLine(0f, desk + 40f, vw, desk + 40f, stroke)
        // Drawer fronts
        stroke.color = 0x55120804; stroke.strokeWidth = 4f
        var dx = cx - 1200f
        while (dx < vw) {
            rect.set(dx + 20f, desk + 70f, dx + 380f, desk + 200f); c.drawRoundRect(rect, 8f, 8f, stroke)
            fill.color = 0xFFB08A4A.toInt()
            c.drawCircle(dx + 200f, desk + 135f, 8f, fill)
            dx += 400f
        }

        lampLight(c, lampX, desk)
        radio(c, cx, desk)
        lamp(c, lampX, desk)
        notepad(c, cx + 300f, desk)
    }

    private fun radio(c: Canvas, cx: Float, desk: Float) {
        val l = cx - 250f
        val r = cx + 250f
        val t = desk - 300f
        // Shadow
        fill.color = 0x66000000
        rect.set(l - 10f, desk - 14f, r + 30f, desk + 14f); c.drawOval(rect, fill)
        // Antenna and signal arcs
        stroke.color = 0xFFB8B8B0.toInt(); stroke.strokeWidth = 6f
        c.drawLine(r - 60f, t + 10f, r + 60f, t - 190f, stroke)
        fill.color = 0xFFDADAD0.toInt(); c.drawCircle(r + 60f, t - 190f, 9f, fill)
        for (i in 1..3) {
            stroke.color = argb(200 - i * 50, 255, 210, 120)
            stroke.strokeWidth = 6f
            val rad = 28f * i + 10f
            rect.set(r + 60f - rad, t - 190f - rad, r + 60f + rad, t - 190f + rad)
            c.drawArc(rect, -70f, 70f, false, stroke)
            c.drawArc(rect, 110f, 70f, false, stroke)
        }
        // Cabinet
        linear(l, t, r, desk, 0xFF8A5230, 0xFF4A2612)
        rect.set(l, t, r, desk); c.drawRoundRect(rect, 36f, 36f, fill)
        fill.shader = null
        stroke.color = 0x33FFE0B0; stroke.strokeWidth = 4f
        rect.set(l + 8f, t + 8f, r - 8f, desk - 8f); c.drawRoundRect(rect, 30f, 30f, stroke)
        // Face panel
        fill.color = 0xFF2A1A10.toInt()
        rect.set(l + 26f, t + 30f, r - 26f, desk - 26f); c.drawRoundRect(rect, 20f, 20f, fill)
        // Speaker grille
        val gx = l + 135f
        val gy = t + 150f
        fill.color = 0xFF5A4630.toInt(); c.drawCircle(gx, gy, 98f, fill)
        c.save()
        path.reset(); path.addCircle(gx, gy, 90f, Path.Direction.CW)
        c.clipPath(path)
        fill.color = 0xFFC2A878.toInt(); c.drawCircle(gx, gy, 90f, fill)
        stroke.color = 0xFF3A2A18.toInt(); stroke.strokeWidth = 7f
        var yy = gy - 90f
        while (yy < gy + 90f) { c.drawLine(gx - 90f, yy, gx + 90f, yy, stroke); yy += 16f }
        c.restore()
        // Dial window
        val dl = cx + 10f
        val dr = r - 46f
        val dt = t + 56f
        val db = t + 150f
        radial((dl + dr) / 2f, (dt + db) / 2f, 220f, 0xFFFFE6A0, 0xFFC9822A)
        rect.set(dl, dt, dr, db); c.drawRoundRect(rect, 14f, 14f, fill)
        fill.shader = null
        stroke.color = 0xFF3A2410.toInt(); stroke.strokeWidth = 2.5f
        val ticks = 24
        for (i in 0..ticks) {
            val tx = dl + 18f + (dr - dl - 36f) * i / ticks
            val len = if (i % 4 == 0) 26f else 14f
            c.drawLine(tx, db - 16f, tx, db - 16f - len, stroke)
        }
        stroke.strokeWidth = 3f
        c.drawLine(dl + 14f, dt + 24f, dr - 14f, dt + 24f, stroke)
        stroke.color = 0xFFC0201A.toInt(); stroke.strokeWidth = 5f
        val needle = dl + 8f + (dr - dl - 16f) * dial
        c.drawLine(needle, dt + 10f, needle, db - 10f, stroke)
        stroke.color = 0xFF6A4A2A.toInt(); stroke.strokeWidth = 6f
        rect.set(dl, dt, dr, db); c.drawRoundRect(rect, 14f, 14f, stroke)
        // Dial glow
        radial((dl + dr) / 2f, (dt + db) / 2f, 260f, 0x55FFC060, 0x00FFC060)
        c.drawCircle((dl + dr) / 2f, (dt + db) / 2f, 260f, fill)
        fill.shader = null
        // Knobs
        knob(c, dl + 50f, t + 215f, 32f)
        knob(c, dr - 50f, t + 215f, 32f)
        fill.color = 0xFF66FF88.toInt(); c.drawCircle((dl + dr) / 2f, t + 215f, 7f, fill)
        radial((dl + dr) / 2f, t + 215f, 26f, 0x8866FF88, 0x0066FF88)
        c.drawCircle((dl + dr) / 2f, t + 215f, 26f, fill)
        fill.shader = null
        // Feet
        fill.color = 0xFF1A0E06.toInt()
        c.drawRect(l + 40f, desk - 4f, l + 80f, desk + 6f, fill)
        c.drawRect(r - 80f, desk - 4f, r - 40f, desk + 6f, fill)
    }

    private fun knob(c: Canvas, x: Float, y: Float, r: Float) {
        radial(x - r * 0.3f, y - r * 0.3f, r * 1.4f, 0xFF4A4038, 0xFF0E0A08)
        c.drawCircle(x, y, r, fill)
        fill.shader = null
        stroke.color = 0xFFD8C090.toInt(); stroke.strokeWidth = 4f
        c.drawLine(x, y, x + r * 0.55f, y - r * 0.55f, stroke)
    }

    private fun lampLight(c: Canvas, x: Float, desk: Float) {
        path.reset()
        path.moveTo(x + 50f, desk - 330f)
        path.lineTo(x + 150f, desk - 300f)
        path.lineTo(x + 330f, desk)
        path.lineTo(x - 110f, desk)
        path.close()
        linear(0f, desk - 330f, 0f, desk, 0x66FFE0A0, 0x22FFE0A0)
        c.drawPath(path, fill)
        fill.shader = null
        rect.set(x - 120f, desk - 22f, x + 340f, desk + 22f)
        radial(x + 110f, desk, 230f, 0x66FFE0A0, 0x00FFE0A0)
        c.drawOval(rect, fill)
        fill.shader = null
    }

    private fun lamp(c: Canvas, x: Float, desk: Float) {
        // Base and arm
        fill.color = 0xFF1E3A30.toInt()
        rect.set(x - 70f, desk - 22f, x + 30f, desk); c.drawRoundRect(rect, 10f, 10f, fill)
        stroke.color = 0xFF2A4A3E.toInt(); stroke.strokeWidth = 12f
        c.drawLine(x - 20f, desk - 20f, x - 60f, desk - 230f, stroke)
        c.drawLine(x - 60f, desk - 230f, x + 60f, desk - 340f, stroke)
        fill.color = 0xFF3A5A4A.toInt(); c.drawCircle(x - 60f, desk - 230f, 12f, fill)
        // Shade
        path.reset()
        path.moveTo(x + 30f, desk - 380f)
        path.lineTo(x + 100f, desk - 370f)
        path.lineTo(x + 170f, desk - 290f)
        path.lineTo(x + 20f, desk - 320f)
        path.close()
        linear(x, desk - 380f, x + 170f, desk - 290f, 0xFF3A6A56, 0xFF1A3A2E)
        c.drawPath(path, fill)
        fill.shader = null
        fill.color = 0xFFFFF2C8.toInt()
        c.drawCircle(x + 98f, desk - 308f, 14f, fill)
    }

    private fun notepad(c: Canvas, x: Float, desk: Float) {
        c.save()
        c.rotate(-6f, x, desk + 15f)
        fill.color = 0x55000000
        rect.set(x - 64f, desk + 6f, x + 74f, desk + 30f); c.drawRect(rect, fill)
        fill.color = 0xFFEDE4C8.toInt()
        rect.set(x - 70f, desk - 6f, x + 70f, desk + 24f); c.drawRect(rect, fill)
        stroke.color = 0x995A6A8A.toInt(); stroke.strokeWidth = 2f
        c.drawLine(x - 60f, desk + 4f, x + 50f, desk + 4f, stroke)
        c.drawLine(x - 60f, desk + 14f, x + 30f, desk + 14f, stroke)
        c.restore()
        stroke.color = 0xFFD8A030.toInt(); stroke.strokeWidth = 8f
        c.drawLine(x - 40f, desk + 34f, x + 80f, desk + 20f, stroke)
        // Mug
        fill.color = 0xFF8A2A22.toInt()
        rect.set(x + 110f, desk - 70f, x + 170f, desk); c.drawRoundRect(rect, 8f, 8f, fill)
        stroke.color = 0xFF8A2A22.toInt(); stroke.strokeWidth = 9f
        rect.set(x + 155f, desk - 56f, x + 192f, desk - 20f); c.drawArc(rect, -90f, 180f, false, stroke)
        stroke.color = 0x44FFFFFF; stroke.strokeWidth = 4f
        path.reset(); path.moveTo(x + 140f, desk - 80f)
        path.cubicTo(x + 120f, desk - 110f, x + 160f, desk - 120f, x + 140f, desk - 150f)
        c.drawPath(path, stroke)
    }

    private fun pinnedMap(c: Canvas, x: Float, y: Float, w: Float) {
        val h = w * 0.78f
        c.save()
        c.rotate(-3f, x, y)
        fill.color = 0x55000000
        rect.set(x - w / 2f + 8f, y - h / 2f + 10f, x + w / 2f + 8f, y + h / 2f + 10f); c.drawRect(rect, fill)
        linear(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f, 0xFFE6D3A3, 0xFFB89A62)
        rect.set(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f); c.drawRect(rect, fill)
        fill.shader = null
        stroke.color = 0x885A4024.toInt(); stroke.strokeWidth = 2f
        for (i in 1..4) {
            val rx = w * 0.09f * i
            rect.set(x - w * 0.1f - rx, y - rx * 0.7f, x - w * 0.1f + rx, y + rx * 0.7f)
            c.drawOval(rect, stroke)
        }
        stroke.color = 0xAA3A6A8A.toInt(); stroke.strokeWidth = 4f
        path.reset(); path.moveTo(x - w / 2f, y + h * 0.3f)
        path.cubicTo(x - w * 0.1f, y + h * 0.1f, x + w * 0.1f, y + h * 0.45f, x + w / 2f, y + h * 0.2f)
        c.drawPath(path, stroke)
        stroke.color = 0xFFB0201A.toInt(); stroke.strokeWidth = 3f
        stroke.pathEffect = android.graphics.DashPathEffect(floatArrayOf(8f, 8f), 0f)
        path.reset(); path.moveTo(x - w * 0.35f, y + h * 0.32f)
        path.quadTo(x, y + h * 0.05f, x + w * 0.28f, y - h * 0.25f)
        c.drawPath(path, stroke)
        stroke.pathEffect = null
        stroke.strokeWidth = 5f
        val ex = x + w * 0.28f
        val ey = y - h * 0.25f
        c.drawLine(ex - 10f, ey - 10f, ex + 10f, ey + 10f, stroke)
        c.drawLine(ex - 10f, ey + 10f, ex + 10f, ey - 10f, stroke)
        c.restore()
        fill.color = 0xFFC0302A.toInt(); c.drawCircle(x - w / 2f + 14f, y - h / 2f + 14f, 7f, fill)
        c.drawCircle(x + w / 2f - 14f, y - h / 2f + 6f, 7f, fill)
    }

    // ---------------------------------------------------------------- Stage 2: beacon

    private fun drawBeacon(c: Canvas) {
        val cx = vw / 2f
        val towerX = cx + min(vw * 0.12f, 220f)
        linear(0f, 0f, 0f, 760f, 0xFF050A1E, 0xFF2A2A5A)
        c.drawRect(0f, 0f, vw, H, fill)
        fill.shader = null
        stars(c, 90, 620f, 31)
        aurora(c)
        // Crescent moon
        val mx = max(120f, cx - vw * 0.32f)
        radial(mx, 150f, 140f, 0x33F2EED8, 0x00F2EED8)
        c.drawCircle(mx, 150f, 140f, fill)
        fill.shader = null
        path.reset()
        path.addCircle(mx, 150f, 46f, Path.Direction.CW)
        val bite = Path().apply { addCircle(mx + 22f, 138f, 42f, Path.Direction.CW) }
        path.op(bite, Path.Op.DIFFERENCE)
        fill.color = 0xFFF2EED8.toInt(); c.drawPath(path, fill)

        mountains(c, 560f, 170f, 0xFF2C3466, 0xFF1C2248, 41, snow = true)
        mountains(c, 640f, 120f, 0xFF1A1F40, 0xFF12162E, 42, snow = false)

        // Ridge
        path.reset()
        path.moveTo(0f, 860f)
        path.cubicTo(vw * 0.3f, 820f, towerX - 260f, 690f, towerX, 680f)
        path.cubicTo(towerX + 260f, 690f, vw * 0.8f, 790f, vw, 820f)
        path.lineTo(vw, H); path.lineTo(0f, H); path.close()
        linear(0f, 680f, 0f, H, 0xFFB8C4E0, 0xFF5A6890)
        c.drawPath(path, fill)
        fill.shader = null

        val by = 360f
        tower(c, towerX, 690f, by)

        // Pines along ridge
        val r = Random(7)
        var x = -40f
        while (x < vw + 40f) {
            if (kotlin.math.abs(x - towerX) > 170f) {
                val ground = ridgeY(x, towerX)
                val h = 110f + r.nextFloat() * 120f
                pine(c, x, ground + 30f, h, 0xFF0C1424.toInt(), snow = true)
            }
            x += 55f + r.nextFloat() * 50f
        }
        // Foreground trees
        x = -60f
        while (x < vw + 60f) {
            if (x < cx - 280f || x > cx + 380f) pine(c, x, H + 40f, 300f + r.nextFloat() * 120f, 0xFF060A14.toInt(), snow = true)
            x += 120f + r.nextFloat() * 60f
        }
        // Lantern-lit trail
        for (i in 0..7) {
            val t = i / 7f
            val px = cx - 120f + (towerX - cx + 120f) * t + if (i % 2 == 0) 14f else -14f
            val py = 980f - (980f - 720f) * t
            fill.color = 0x66222A44
            rect.set(px - 9f * (1.2f - t), py - 4f, px + 9f * (1.2f - t), py + 4f); c.drawOval(rect, fill)
        }
        snowfall(c, 70, 77)
    }

    private fun ridgeY(x: Float, towerX: Float): Float {
        return if (x < towerX) {
            val t = (x / towerX).coerceIn(0f, 1f)
            860f + (680f - 860f) * (t * t * (3f - 2f * t))
        } else {
            val span = max(1f, vw - towerX)
            val t = ((x - towerX) / span).coerceIn(0f, 1f)
            680f + (820f - 680f) * (t * t * (3f - 2f * t))
        }
    }


    private fun tower(c: Canvas, x: Float, base: Float, beaconY: Float) {
        val top = beaconY + 120f
        stroke.color = 0xFF141826.toInt()
        stroke.strokeWidth = 10f
        c.drawLine(x - 110f, base, x - 60f, top, stroke)
        c.drawLine(x + 110f, base, x + 60f, top, stroke)
        stroke.strokeWidth = 5f
        val levels = 4
        for (i in 0 until levels) {
            val t0 = i / levels.toFloat()
            val t1 = (i + 1) / levels.toFloat()
            val y0 = base + (top - base) * t0
            val y1 = base + (top - base) * t1
            val w0 = 110f + (60f - 110f) * t0
            val w1 = 110f + (60f - 110f) * t1
            c.drawLine(x - w0, y0, x + w1, y1, stroke)
            c.drawLine(x + w0, y0, x - w1, y1, stroke)
            c.drawLine(x - w1, y1, x + w1, y1, stroke)
        }
        // Cab
        fill.color = 0xFF1C2236.toInt()
        rect.set(x - 80f, top - 90f, x + 80f, top); c.drawRect(rect, fill)
        for (i in 0..3) {
            fill.color = if (shutters and (1 shl i) != 0) 0xFFADCDE1.toInt() else 0xFF363F57.toInt()
            rect.set(x - 70f + i * 36f, top - 74f, x - 40f + i * 36f, top - 34f); c.drawRect(rect, fill)
        }
        fill.color = 0xFF1C2236.toInt()
        rect.set(x - 96f, top - 8f, x + 96f, top + 6f); c.drawRect(rect, fill)
        stroke.color = 0xFF1C2236.toInt(); stroke.strokeWidth = 4f
        var rx = x - 92f
        while (rx <= x + 92f) { c.drawLine(rx, top - 30f, rx, top, stroke); rx += 23f }
        c.drawLine(x - 96f, top - 30f, x + 96f, top - 30f, stroke)
        // Roof
        path.reset()
        path.moveTo(x - 100f, top - 88f); path.lineTo(x, top - 130f); path.lineTo(x + 100f, top - 88f); path.close()
        fill.color = 0xFF0E1220.toInt(); c.drawPath(path, fill)
        fill.color = 0xFFE6ECF6.toInt()
        path.reset()
        path.moveTo(x - 100f, top - 88f); path.lineTo(x, top - 130f); path.lineTo(x + 100f, top - 88f)
        path.lineTo(x + 70f, top - 96f); path.lineTo(x, top - 120f); path.lineTo(x - 70f, top - 96f); path.close()
        c.drawPath(path, fill)
        // Beacon
        fill.color = 0xFF0E1220.toInt()
        c.drawRect(x - 6f, beaconY, x + 6f, top - 128f, fill)
        fill.color = 0xFF8599A8.toInt()
        c.drawCircle(x, beaconY, 24f, fill)
        fill.shader = null
    }

    private fun aurora(c: Canvas) {
        for (i in 0..2) {
            path.reset()
            val y = 180f + i * 50f
            path.moveTo(0f, y)
            path.cubicTo(vw * 0.3f, y - 120f, vw * 0.6f, y + 120f, vw, y - 40f)
            path.lineTo(vw, y + 70f)
            path.cubicTo(vw * 0.6f, y + 200f, vw * 0.3f, y - 20f, 0f, y + 90f)
            path.close()
            linear(0f, y - 60f, 0f, y + 120f, 0x0050FFB0, if (i == 1) 0x2A7A80FF else 0x2A50FFB0)
            c.drawPath(path, fill)
        }
        fill.shader = null
    }

    // ---------------------------------------------------------------- Stage 3: dawn

    private fun drawDawn(c: Canvas) {
        val cx = vw / 2f
        val sunX = cx + min(vw * 0.18f, 260f)
        val horizon = 600f
        fill.color = OPAQUE
        fill.shader = LinearGradient(
            0f, 0f, 0f, horizon,
            intArrayOf(0xFF3A5A8C.toInt(), 0xFF9A8AB0.toInt(), 0xFFF2A884.toInt(), 0xFFFFD890.toInt()),
            floatArrayOf(0f, 0.45f, 0.8f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, vw, H, fill)
        fill.shader = null
        stars(c, 18, 220f, 13, maxAlpha = 110)
        // Sun and rays
        radial(sunX, horizon - 20f, 520f, 0xAAFFE6A0, 0x00FFE6A0)
        c.drawCircle(sunX, horizon - 20f, 520f, fill)
        fill.shader = null
        for (i in 0 until 9) {
            c.save()
            c.rotate(-80f + i * 20f, sunX, horizon - 20f)
            path.reset()
            path.moveTo(sunX - 6f, horizon - 20f); path.lineTo(sunX - 40f, horizon - 900f)
            path.lineTo(sunX + 40f, horizon - 900f); path.lineTo(sunX + 6f, horizon - 20f); path.close()
            linear(0f, horizon - 20f, 0f, horizon - 700f, 0x30FFF0C0, 0x00FFF0C0)
            c.drawPath(path, fill)
            c.restore()
        }
        fill.shader = null
        fill.color = 0xFFFFF2C8.toInt(); c.drawCircle(sunX, horizon - 10f, 70f, fill)
        // Clouds
        cloud(c, cx - vw * 0.28f, 190f, 1.1f)
        cloud(c, cx + vw * 0.3f, 120f, 0.8f)
        // Birds
        stroke.color = 0xAA3A2A40.toInt(); stroke.strokeWidth = 4f
        for ((bx, byy) in listOf(-160f to 260f, -120f to 290f, -200f to 300f)) {
            val px = sunX + bx
            path.reset(); path.moveTo(px - 16f, byy); path.quadTo(px - 8f, byy - 10f, px, byy)
            path.quadTo(px + 8f, byy - 10f, px + 16f, byy)
            c.drawPath(path, stroke)
        }

        mountains(c, horizon - 60f, 190f, 0xFF9A7AA8, 0xFFC898A8, 41, snow = true, snowColor = 0xFFFFE8D8)
        // Distant lookout, beacon resting
        val lx = min(sunX + 240f, vw - 60f)
        stroke.color = 0xFF5A4A6A.toInt(); stroke.strokeWidth = 3f
        c.drawLine(lx - 14f, horizon + 10f, lx - 7f, horizon - 50f, stroke)
        c.drawLine(lx + 14f, horizon + 10f, lx + 7f, horizon - 50f, stroke)
        fill.color = 0xFF5A4A6A.toInt(); c.drawRect(lx - 12f, horizon - 66f, lx + 12f, horizon - 50f, fill)
        mountains(c, horizon + 40f, 110f, 0xFF6A5A88, 0xFF8A7098, 42, snow = false)

        // Snowfield
        path.reset()
        path.moveTo(0f, 720f)
        path.cubicTo(vw * 0.3f, 680f, vw * 0.6f, 760f, vw, 700f)
        path.lineTo(vw, H); path.lineTo(0f, H); path.close()
        linear(0f, 690f, 0f, H, 0xFFFFF0E4, 0xFFB8C4E6)
        c.drawPath(path, fill)
        fill.shader = null

        // Trees behind cabin
        val r = Random(19)
        var x = -30f
        while (x < vw + 30f) {
            pine(c, x, 735f + r.nextFloat() * 20f, 90f + r.nextFloat() * 80f, 0xFF3A4A5A.toInt(), snow = true)
            x += 45f + r.nextFloat() * 50f
        }
        val cabinX = cx - min(vw * 0.12f, 180f)
        cabin(c, cabinX, 820f)
        // Footprints leading home
        for (i in 0..10) {
            val t = i / 10f
            val px = cabinX + 30f + (cx + 140f - cabinX) * t + if (i % 2 == 0) 10f else -10f
            val py = 840f + (1000f - 840f) * t
            fill.color = 0x557A88B8
            rect.set(px - 6f - 8f * t, py - 3f - 2f * t, px + 6f + 8f * t, py + 3f + 2f * t)
            c.drawOval(rect, fill)
        }
        // Foreground framing pines
        x = -60f
        while (x < vw + 60f) {
            if (x < cx - 340f || x > cx + 380f) pine(c, x, H + 40f, 320f + r.nextFloat() * 120f, 0xFF1E2A3A.toInt(), snow = true)
            x += 130f + r.nextFloat() * 60f
        }
        // Warm wash of morning light
        radial(sunX, horizon, max(vw, H), 0x33FFC080, 0x00FFC080)
        c.drawRect(0f, 0f, vw, H, fill)
        fill.shader = null
    }

    private fun cabin(c: Canvas, x: Float, base: Float) {
        val w = 230f
        val h = 120f
        // Shadow
        fill.color = 0x447A88B8
        rect.set(x - w * 0.7f, base - 14f, x + w * 0.8f, base + 20f); c.drawOval(rect, fill)
        // Smoke
        for (i in 0..5) {
            val t = i / 5f
            fill.color = argb((140 * (1f - t)).toInt() + 20, 236, 230, 236)
            c.drawCircle(x + 60f + 40f * t + 18f * kotlin.math.sin(t * 6f), base - h - 120f - 260f * t, 18f + 40f * t, fill)
        }
        // Chimney
        fill.color = 0xFF5A4A44.toInt()
        c.drawRect(x + 45f, base - h - 110f, x + 80f, base - h - 20f, fill)
        // Log walls
        linear(0f, base - h, 0f, base, 0xFF7A4A2A, 0xFF4A2A16)
        rect.set(x - w / 2f, base - h, x + w / 2f, base); c.drawRect(rect, fill)
        fill.shader = null
        stroke.color = 0x663A1E0E; stroke.strokeWidth = 3f
        var y = base - h + 15f
        while (y < base) { c.drawLine(x - w / 2f, y, x + w / 2f, y, stroke); y += 15f }
        // Door and windows
        fill.color = 0xFF3A2010.toInt()
        rect.set(x - 22f, base - 76f, x + 22f, base); c.drawRect(rect, fill)
        for (wx in floatArrayOf(x - 76f, x + 52f)) {
            radial(wx + 12f, base - 60f, 50f, 0x88FFC060, 0x00FFC060)
            c.drawCircle(wx + 12f, base - 60f, 50f, fill)
            fill.shader = null
            fill.color = 0xFFFFC870.toInt()
            rect.set(wx, base - 78f, wx + 26f, base - 44f); c.drawRect(rect, fill)
            stroke.color = 0xFF3A2010.toInt(); stroke.strokeWidth = 3f
            c.drawLine(wx + 13f, base - 78f, wx + 13f, base - 44f, stroke)
            c.drawLine(wx, base - 61f, wx + 26f, base - 61f, stroke)
        }
        // Roof with snow
        path.reset()
        path.moveTo(x - w / 2f - 26f, base - h + 6f); path.lineTo(x, base - h - 90f)
        path.lineTo(x + w / 2f + 26f, base - h + 6f); path.close()
        fill.color = 0xFF3A2418.toInt(); c.drawPath(path, fill)
        path.reset()
        path.moveTo(x - w / 2f - 30f, base - h + 2f); path.lineTo(x, base - h - 98f)
        path.lineTo(x + w / 2f + 30f, base - h + 2f)
        path.quadTo(x + w / 2f, base - h - 10f, x + w * 0.3f, base - h - 6f)
        path.quadTo(x, base - h - 20f, x - w * 0.3f, base - h - 6f)
        path.quadTo(x - w / 2f, base - h - 10f, x - w / 2f - 30f, base - h + 2f)
        path.close()
        linear(0f, base - h - 98f, 0f, base - h, 0xFFFFFFFF, 0xFFE0E6F4)
        c.drawPath(path, fill)
        fill.shader = null
    }

    private fun cloud(c: Canvas, x: Float, y: Float, s: Float) {
        fill.color = 0x66FFE8E0
        c.drawCircle(x, y, 50f * s, fill)
        c.drawCircle(x + 60f * s, y - 20f * s, 64f * s, fill)
        c.drawCircle(x + 130f * s, y, 48f * s, fill)
        rect.set(x - 40f * s, y - 10f * s, x + 170f * s, y + 40f * s)
        c.drawRoundRect(rect, 30f * s, 30f * s, fill)
    }

    // ---------------------------------------------------------------- shared helpers

    private fun mountains(
        c: Canvas,
        baseY: Float,
        amp: Float,
        top: Long,
        bottom: Long,
        seed: Int,
        snow: Boolean,
        snowColor: Long = 0xFFDDE4F4,
    ) {
        val r = Random(seed)
        val peaks = ArrayList<Pair<Float, Float>>()
        var x = -100f
        var up = true
        while (x < vw + 200f) {
            val y = if (up) baseY - amp * (0.5f + r.nextFloat() * 0.5f) else baseY - amp * r.nextFloat() * 0.3f
            peaks.add(x to y)
            x += 120f + r.nextFloat() * 140f
            up = !up
        }
        path.reset()
        path.moveTo(-100f, H)
        for ((px, py) in peaks) path.lineTo(px, py)
        path.lineTo(vw + 200f, H)
        path.close()
        linear(0f, baseY - amp, 0f, baseY + 200f, top, bottom)
        c.drawPath(path, fill)
        fill.shader = null
        if (!snow) return
        fill.color = snowColor.toInt()
        for (i in 1 until peaks.size - 1) {
            val (px, py) = peaks[i]
            val (lx, ly) = peaks[i - 1]
            val (rx, ry) = peaks[i + 1]
            if (py > ly || py > ry) continue
            val d = 0.22f
            path.reset()
            path.moveTo(px, py)
            path.lineTo(px + (rx - px) * d, py + (ry - py) * d)
            path.lineTo(px + (rx - px) * d * 0.5f, py + (ry - py) * d * 0.75f)
            path.lineTo(px, py + (ry - py) * d * 0.9f)
            path.lineTo(px + (lx - px) * d * 0.5f, py + (ly - py) * d * 0.7f)
            path.lineTo(px + (lx - px) * d, py + (ly - py) * d)
            path.close()
            c.drawPath(path, fill)
        }
    }

    private fun pine(c: Canvas, x: Float, base: Float, h: Float, color: Int, snow: Boolean) {
        val w = h * 0.42f
        fill.color = 0xFF1A120C.toInt()
        c.drawRect(x - w * 0.06f, base - h * 0.12f, x + w * 0.06f, base, fill)
        for (tier in 0..2) {
            val tb = base - h * 0.1f - tier * h * 0.26f
            val tw = w * (1f - tier * 0.24f)
            val tt = tb - h * 0.42f
            path.reset()
            path.moveTo(x, tt)
            path.lineTo(x + tw / 2f, tb)
            path.quadTo(x, tb - h * 0.05f, x - tw / 2f, tb)
            path.close()
            fill.color = color
            c.drawPath(path, fill)
            if (snow) {
                fill.color = 0xCCE8EEF8.toInt()
                path.reset()
                path.moveTo(x, tt)
                path.lineTo(x + tw * 0.18f, tt + h * 0.16f)
                path.quadTo(x, tt + h * 0.12f, x - tw * 0.2f, tt + h * 0.17f)
                path.close()
                c.drawPath(path, fill)
            }
        }
    }

    private fun stars(c: Canvas, count: Int, maxY: Float, seed: Int, maxAlpha: Int = 255) {
        val r = Random(seed)
        repeat(count) {
            val a = r.nextInt(maxAlpha / 3, maxAlpha + 1)
            fill.color = argb(a, 255, 250, 235)
            val sx = r.nextFloat() * vw
            val sy = r.nextFloat() * maxY
            val sr = 1f + r.nextFloat() * 2.2f
            c.drawCircle(sx, sy, sr, fill)
            if (sr > 2.8f) {
                stroke.color = argb(a / 2, 255, 250, 235); stroke.strokeWidth = 1.2f
                c.drawLine(sx - sr * 3f, sy, sx + sr * 3f, sy, stroke)
                c.drawLine(sx, sy - sr * 3f, sx, sy + sr * 3f, stroke)
            }
        }
    }

    private fun snowfall(c: Canvas, count: Int, seed: Int) {
        val r = Random(seed)
        val n = (count * vw / 1000f).toInt()
        repeat(n) {
            fill.color = argb(r.nextInt(110, 230), 255, 255, 255)
            c.drawCircle(r.nextFloat() * vw, r.nextFloat() * H, 1.5f + r.nextFloat() * 3f, fill)
        }
    }

    private fun vignette(c: Canvas, edge: Int) {
        val cx = vw / 2f
        fill.color = OPAQUE
        fill.shader = RadialGradient(
            cx, H * 0.48f, max(vw, H) * 0.78f,
            intArrayOf(0, 0, edge), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, vw, H, fill)
        fill.shader = null
    }

    private fun linear(x0: Float, y0: Float, x1: Float, y1: Float, from: Long, to: Long) {
        fill.color = OPAQUE
        fill.shader = LinearGradient(x0, y0, x1, y1, from.toInt(), to.toInt(), Shader.TileMode.CLAMP)
    }

    private fun radial(x: Float, y: Float, r: Float, from: Long, to: Long) {
        fill.color = OPAQUE
        fill.shader = RadialGradient(x, y, max(r, 1f), from.toInt(), to.toInt(), Shader.TileMode.CLAMP)
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private companion object {
        const val H = 1000f
        const val FLOOR = 830f
        const val OPAQUE = -0x1000000
    }
}
