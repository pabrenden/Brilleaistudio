package com.example.hardware

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates transparent-lens AR 576x136 1-bit monochrome BMP graphics for Even Realities G1.
 *
 * Waveguide optical principle:
 * - Background is dark/unlit (0 emission on the real glass lens).
 * - Text, arrows, and thin vector reticles are illuminated in phosphor green.
 * - Large solid fills are avoided so your real-world view stays crystal clear.
 *
 * Even G1 1-bit BMP hardware polarity:
 * - Bit 1 (white paper / 0x00FFFFFF) = LED OFF (transparent)
 * - Bit 0 (black ink   / 0x00000000) = GREEN LED ON
 */
object EvenG1Graphics {

    const val WIDTH = 576
    const val HEIGHT = 136

    private val CANVAS_BG = Color.rgb(2, 6, 4)
    private val HUD_GREEN = Color.rgb(0, 255, 132)

    internal fun createHudCanvas(): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(CANVAS_BG)
        return bmp to c
    }

    internal fun strokePaint(width: Float = 2.5f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = HUD_GREEN
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    internal fun fillPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = HUD_GREEN
        style = Paint.Style.FILL
    }

    internal fun bgCutoutPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = CANVAS_BG
        style = Paint.Style.FILL
    }

    internal fun textPaint(
        size: Float,
        bold: Boolean = false,
        mono: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = HUD_GREEN
        textSize = size
        textAlign = align
        typeface = when {
            mono && bold -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            mono -> Typeface.MONOSPACE
            bold -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            else -> Typeface.SANS_SERIF
        }
    }

    internal fun drawCornerReticles(c: Canvas, p: Paint, m: Float = 4f, len: Float = 14f) {
        val r = WIDTH - m
        val b = HEIGHT - m
        // Top-left
        c.drawLine(m, m + len, m, m, p)
        c.drawLine(m, m, m + len, m, p)
        // Top-right
        c.drawLine(r - len, m, r, m, p)
        c.drawLine(r, m, r, m + len, p)
        // Bottom-left
        c.drawLine(m, b - len, m, b, p)
        c.drawLine(m, b, m + len, b, p)
        // Bottom-right
        c.drawLine(r - len, b, r, b, p)
        c.drawLine(r, b - len, r, b, p)
    }

    fun renderNavigationBmp(
        arrowSymbol: String,
        instruction: String,
        distanceMeters: Int,
        stepIndex: Int,
        totalSteps: Int,
        headingDeg: Float,
        destinationName: String,
        speedKmh: Int? = null,
        speedLimitKmh: Int? = null,
        nearestAlertBadge: String? = null,
        nearestAlertDistMeters: Int? = null,
        isSlipperyRisk: Boolean = false
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2.2f)
        val arrowStroke = strokePaint(7.5f)
        val fillP = fillPaint()

        // Optical target bracket around arrow zone (10..124, 8..128)
        val bx1 = 10f
        val by1 = 8f
        val bx2 = 124f
        val by2 = 128f
        val arm = 16f
        c.drawLine(bx1, by1 + arm, bx1, by1, lineP)
        c.drawLine(bx1, by1, bx1 + arm, by1, lineP)
        c.drawLine(bx2 - arm, by1, bx2, by1, lineP)
        c.drawLine(bx2, by1, bx2, by1 + arm, lineP)
        c.drawLine(bx1, by2 - arm, bx1, by2, lineP)
        c.drawLine(bx1, by2, bx1 + arm, by2, lineP)
        c.drawLine(bx2 - arm, by2, bx2, by2, lineP)
        c.drawLine(bx2, by2 - arm, bx2, by2, lineP)

        // Subtle compass ring ticks around center (67, 68)
        val cx = 67f
        val cy = 68f
        for (i in 0 until 12) {
            val rad = Math.toRadians((i * 30.0) - headingDeg)
            val rIn = if (i % 3 == 0) 47f else 50f
            val rOut = 54f
            c.drawLine(
                cx + (cos(rad) * rIn).toFloat(),
                cy + (sin(rad) * rIn).toFloat(),
                cx + (cos(rad) * rOut).toFloat(),
                cy + (sin(rad) * rOut).toFloat(),
                lineP
            )
        }
        drawManeuverArrow(c, arrowSymbol, cx, cy, arrowStroke, fillP)

        // Top row: Distance + optional Speed Limit circle + Alert/Compass chip
        val distLabel = if (distanceMeters >= 1000) {
            String.format("%.1f km", distanceMeters / 1000f)
        } else {
            "$distanceMeters m"
        }
        c.drawText(distLabel, 142f, 40f, textPaint(32f, bold = true))

        if (speedLimitKmh != null) {
            c.drawCircle(296f, 27f, 16f, strokePaint(2.2f))
            c.drawText(
                "$speedLimitKmh",
                296f,
                33f,
                textPaint(16f, bold = true, mono = true, align = Paint.Align.CENTER)
            )
        }

        val urgentAlert = nearestAlertBadge != null &&
            ((nearestAlertDistMeters != null && nearestAlertDistMeters <= 1200) || isSlipperyRisk)
        val compassDir = headingToCardinal(headingDeg)
        val chipText = if (urgentAlert) {
            val dTxt = nearestAlertDistMeters?.let {
                if (it < 1000) " ${it}m" else String.format(" %.1fkm", it / 1000f)
            }.orEmpty()
            "⚠ ${nearestAlertBadge?.take(9)}$dTxt"
        } else {
            val spdPart = speedKmh?.let { "${it}km/t • " }.orEmpty()
            "$spdPart$compassDir ${headingDeg.toInt()}° • ${stepIndex + 1}/${totalSteps.coerceAtLeast(1)}"
        }

        val chipLeft = if (speedLimitKmh != null) 324f else 306f
        if (urgentAlert) {
            c.drawRoundRect(chipLeft, 10f, 566f, 42f, 8f, 8f, fillP)
            val invPaint = textPaint(16f, bold = true, mono = true, align = Paint.Align.CENTER).apply {
                color = Color.BLACK
            }
            c.drawText(chipText.take(20), (chipLeft + 566f) / 2f, 32f, invPaint)
        } else {
            c.drawRoundRect(chipLeft, 10f, 566f, 42f, 8f, 8f, lineP)
            c.drawText(chipText.take(22), (chipLeft + 566f) / 2f, 32f, textPaint(16f, bold = true, mono = true, align = Paint.Align.CENTER))
        }

        // Middle: Up to 2 clean lines of instruction
        val instrP = textPaint(22f, bold = true)
        val lines = wrapSimple(instruction, 34)
        lines.take(2).forEachIndexed { idx, line ->
            c.drawText(line, 142f, 73f + idx * 26f, instrP)
        }

        // Bottom: Speed / nearest radar / destination + step dots
        val bottomLeft = buildString {
            if (speedKmh != null) append("${speedKmh}km/t ")
            if (!urgentAlert && nearestAlertBadge != null && nearestAlertDistMeters != null) {
                val d = if (nearestAlertDistMeters < 1000) "${nearestAlertDistMeters}m"
                else String.format("%.1fkm", nearestAlertDistMeters / 1000f)
                append("• ${nearestAlertBadge.take(8)} $d")
            } else {
                if (isSlipperyRisk) append("• GLATT ")
                append("• ${destinationName.take(16)}")
            }
        }.trim()
        c.drawText(bottomLeft.take(30), 142f, 124f, textPaint(16f, mono = true))
        val dotsTotal = totalSteps.coerceIn(1, 7)
        val activeDot = ((stepIndex.toFloat() / totalSteps.coerceAtLeast(1)) * dotsTotal).toInt().coerceIn(0, dotsTotal - 1)
        val startDotX = 562f - (dotsTotal - 1) * 15f
        for (i in 0 until dotsTotal) {
            val dx = startDotX + i * 15f
            val dy = 119f
            if (i <= activeDot) {
                c.drawCircle(dx, dy, 4.2f, fillP)
            } else {
                c.drawCircle(dx, dy, 4.2f, lineP)
            }
        }

        return bmp
    }

    fun renderGlassesMenuBmp(items: List<String>, selectedIndex: Int): Bitmap {
        val (bmp, c) = createHudCanvas()
        val frameP = strokePaint(2.2f)
        val thinP = strokePaint(1.5f)
        val fillP = fillPaint()

        // Header line with counter
        c.drawText("BRILLE-MENY", 10f, 23f, textPaint(20f, bold = true, mono = true))
        c.drawText(
            "1x Flytt • 2x Åpne • ${selectedIndex + 1}/${items.size.coerceAtLeast(1)}",
            WIDTH - 10f,
            23f,
            textPaint(17f, mono = true, align = Paint.Align.RIGHT)
        )
        c.drawLine(10f, 31f, WIDTH - 10f, 31f, thinP)

        // Sliding window of 3 items: active item gets an OUTLINED reticle pill (zero green glare!)
        val windowStart = (selectedIndex - 1).coerceIn(0, (items.size - 3).coerceAtLeast(0))
        val visible = items.drop(windowStart).take(3)
        val itemBoldP = textPaint(22f, bold = true)
        val itemNormalP = textPaint(20f, bold = false)

        visible.forEachIndexed { offset, label ->
            val actualIdx = windowStart + offset
            val isSelected = actualIdx == selectedIndex
            val top = 38f + offset * 32f
            if (isSelected) {
                c.drawRoundRect(10f, top, WIDTH - 10f, top + 28f, 8f, 8f, frameP)
                // Small chevron triangle on left
                val tri = Path().apply {
                    moveTo(22f, top + 7f)
                    lineTo(34f, top + 14f)
                    lineTo(22f, top + 21f)
                    close()
                }
                c.drawPath(tri, fillP)
                c.drawText("${actualIdx + 1}. $label", 44f, top + 21f, itemBoldP)
            } else {
                c.drawText("${actualIdx + 1}. $label", 44f, top + 21f, itemNormalP)
            }
        }
        return bmp
    }

    fun renderRunnerGameBmp(
        playerY: Float,
        obstacleX: Float,
        score: Int,
        gameOver: Boolean
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val fillP = fillPaint()
        val cutP = bgCutoutPaint()
        val lineP = strokePaint(2.4f)
        val dashedGround = strokePaint(2.5f).apply {
            pathEffect = DashPathEffect(floatArrayOf(18f, 10f), 0f)
        }

        drawCornerReticles(c, strokePaint(2f), m = 4f, len = 10f)

        // Ground baseline + speed ticks
        c.drawLine(12f, 118f, WIDTH - 12f, 118f, lineP)
        c.drawLine(12f, 125f, WIDTH - 12f, 125f, dashedGround)

        // Cyber-dino pixel silhouette at x = 70
        val px = 70f
        val py = 86f - (playerY.coerceIn(0f, 1f) * 60f)
        // Body + head + tail + legs
        c.drawRoundRect(px + 6f, py + 10f, px + 24f, py + 24f, 3f, 3f, fillP) // torso
        c.drawRoundRect(px + 14f, py, px + 32f, py + 14f, 3f, 3f, fillP) // head
        c.drawRect(px, py + 12f, px + 8f, py + 19f, fillP) // tail
        c.drawRect(px + 8f, py + 24f, px + 13f, py + 32f, fillP) // back leg
        c.drawRect(px + 18f, py + 24f, px + 23f, py + 32f, fillP) // front leg
        c.drawCircle(px + 25f, py + 6f, 2.2f, cutP) // eye cutout

        // Spiky obstacle
        val ox = (obstacleX * (WIDTH - 40f)) + 16f
        val spike = Path().apply {
            moveTo(ox, 118f)
            lineTo(ox + 9f, 80f)
            lineTo(ox + 18f, 118f)
            close()
        }
        c.drawPath(spike, lineP)
        c.drawLine(ox + 9f, 82f, ox + 9f, 118f, lineP)

        // Header + Score
        c.drawText("FLIC RUNNER", 16f, 26f, textPaint(20f, bold = true, mono = true))
        c.drawText("SCORE: $score", WIDTH - 16f, 26f, textPaint(22f, bold = true, mono = true, align = Paint.Align.RIGHT))

        if (gameOver) {
            c.drawRoundRect(130f, 44f, WIDTH - 130f, 84f, 10f, 10f, lineP)
            c.drawText(
                "KRÆSJ! Flic 1x: Ny runde",
                WIDTH / 2f,
                71f,
                textPaint(20f, bold = true, align = Paint.Align.CENTER)
            )
        }
        return bmp
    }

    fun renderTimerHudBmp(
        title: String,
        timeFormatted: String,
        phaseLabel: String,
        progress: Float
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val thinP = strokePaint(2f)
        val thickArcP = strokePaint(6.5f)
        drawCornerReticles(c, thinP)

        // Left circular gauge
        val gaugeRect = RectF(22f, 18f, 122f, 118f)
        c.drawCircle(72f, 68f, 50f, strokePaint(1.5f))
        val sweep = (progress.coerceIn(0f, 1f) * 360f)
        c.drawArc(gaugeRect, -90f, sweep, false, thickArcP)
        val pct = (progress.coerceIn(0f, 1f) * 100).toInt()
        c.drawText("$pct%", 72f, 75f, textPaint(22f, bold = true, mono = true, align = Paint.Align.CENTER))

        // Right: Title, phase pill outline, huge clock, segmented progress bar
        c.drawText(title.uppercase().take(24), 146f, 34f, textPaint(20f, bold = true))
        c.drawRoundRect(146f, 46f, 300f, 76f, 8f, 8f, thinP)
        c.drawText(phaseLabel.take(14), 223f, 68f, textPaint(18f, bold = true, mono = true, align = Paint.Align.CENTER))

        c.drawText(timeFormatted, WIDTH - 20f, 84f, textPaint(56f, bold = true, mono = true, align = Paint.Align.RIGHT))

        // Segmented hollow bottom progress ticks
        val segments = 16
        val segStart = 146f
        val segW = (WIDTH - 20f - segStart) / segments
        val filledSegs = (progress.coerceIn(0f, 1f) * segments).toInt()
        val fillP = fillPaint()
        for (i in 0 until segments) {
            val sx = segStart + i * segW + 2f
            if (i < filledSegs) {
                c.drawRect(sx, 104f, sx + segW - 5f, 118f, fillP)
            } else {
                c.drawRect(sx, 104f, sx + segW - 5f, 118f, thinP)
            }
        }
        return bmp
    }

    fun renderFlashcardBmp(
        language: String,
        frontWord: String,
        backMeaning: String,
        revealed: Boolean,
        indexLabel: String
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2f)
        val dashedP = strokePaint(1.5f).apply {
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        drawCornerReticles(c, lineP)

        c.drawText("SPRÅK • ${language.uppercase()}", 18f, 30f, textPaint(18f, bold = true, mono = true))
        c.drawText(indexLabel, WIDTH - 18f, 30f, textPaint(18f, mono = true, align = Paint.Align.RIGHT))

        c.drawText(frontWord.take(26), 18f, 72f, textPaint(34f, bold = true))
        c.drawLine(18f, 84f, WIDTH - 18f, 84f, dashedP)

        if (revealed) {
            c.drawText("= ${backMeaning.take(32)}", 18f, 116f, textPaint(26f, bold = true))
        } else {
            c.drawText("Flic 1x: Snu kort  •  2x: Neste glose", 18f, 115f, textPaint(19f, mono = true))
        }
        return bmp
    }

    fun renderWeatherCryptoBmp(
        locationLabel: String,
        tempCelsius: String,
        windKmh: String,
        weatherDesc: String,
        btcNok: String,
        ethNok: String,
        updatedAt: String
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2.2f)
        drawCornerReticles(c, lineP)

        // Left: Weather vector icon + temperature
        drawWeatherSymbol(c, weatherDesc, cx = 48f, cy = 54f, lineP)
        c.drawText(locationLabel.uppercase().take(12), 18f, 26f, textPaint(16f, mono = true))
        c.drawText(tempCelsius, 94f, 66f, textPaint(36f, bold = true))
        c.drawText("${weatherDesc.take(14)} • $windKmh", 18f, 112f, textPaint(19f))

        // Vertical divider
        c.drawLine(298f, 16f, 298f, HEIGHT - 16f, strokePaint(1.5f))

        // Right: Crypto NOK prices
        c.drawText("MARKED (NOK)  $updatedAt", 316f, 26f, textPaint(16f, mono = true))
        c.drawText("BTC  $btcNok", 316f, 68f, textPaint(24f, bold = true, mono = true))
        c.drawText("ETH  $ethNok", 316f, 108f, textPaint(22f, mono = true))

        return bmp
    }

    /**
     * Universal crisp waveguide card with AR corner reticles for AI responses, Kamera-Syn,
     * Co-Pilot suggestions, and HUD pinned notes.
     */
    fun renderHudCardBmp(
        tag: String,
        clockText: String,
        title: String,
        body: String
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2f)
        drawCornerReticles(c, lineP)

        c.drawText(tag.uppercase().take(32), 16f, 24f, textPaint(16f, bold = true, mono = true))
        if (clockText.isNotBlank()) {
            c.drawText(clockText, WIDTH - 16f, 24f, textPaint(16f, mono = true, align = Paint.Align.RIGHT))
        }
        c.drawLine(16f, 31f, WIDTH - 16f, 31f, strokePaint(1.5f))

        val titleClean = title.trim()
        val bodyClean = body.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        if (titleClean.isNotBlank() && !bodyClean.startsWith(titleClean)) {
            c.drawText(titleClean.take(40), 16f, 52f, textPaint(19f, bold = true))
            val bodyLines = wrapSimple(bodyClean, 44)
            val fontSize = if (bodyLines.size >= 3) 17f else 19f
            val stepY = if (bodyLines.size >= 3) 22f else 25f
            bodyLines.take(3).forEachIndexed { i, line ->
                c.drawText(line, 16f, 77f + i * stepY, textPaint(fontSize))
            }
        } else {
            val bodyLines = wrapSimple(bodyClean, 44)
            val fontSize = if (bodyLines.size >= 4) 17f else 20f
            val stepY = if (bodyLines.size >= 4) 22f else 26f
            bodyLines.take(4).forEachIndexed { i, line ->
                c.drawText(line, 16f, 56f + i * stepY, textPaint(fontSize, bold = i == 0))
            }
        }
        return bmp
    }

    fun renderSpeedDashBmp(
        speedKmh: Int,
        maxSpeedKmh: Int,
        tripKm: Float,
        headingDeg: Float,
        tempCelsius: String,
        nextTurnHint: String,
        speedLimitKmh: Int? = null,
        nearestAlertBadge: String? = null,
        nearestAlertDistMeters: Int? = null,
        isSlipperyRisk: Boolean = false
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val thinP = strokePaint(2f)
        val arcP = strokePaint(6f)
        val fillP = fillPaint()
        drawCornerReticles(c, thinP)

        // Left: Speedometer gauge arc (cx=84, cy=78, r=52)
        val gaugeRect = RectF(28f, 22f, 140f, 134f)
        c.drawArc(gaugeRect, 150f, 240f, false, strokePaint(2f))
        val speedFrac = (speedKmh.toFloat() / 120f).coerceIn(0f, 1f)
        c.drawArc(gaugeRect, 150f, 240f * speedFrac, false, arcP)

        c.drawText("$speedKmh", 84f, 84f, textPaint(40f, bold = true, mono = true, align = Paint.Align.CENTER))
        c.drawText("km/t", 84f, 108f, textPaint(16f, mono = true, align = Paint.Align.CENTER))

        // Right: Telemetry metrics + Speed limit + Radar warning
        val dir = headingToCardinal(headingDeg)
        c.drawText(
            String.format("TUR %.1f km • %s %d° • %s", tripKm, dir, headingDeg.toInt(), tempCelsius),
            158f,
            28f,
            textPaint(15f, mono = true)
        )
        if (speedLimitKmh != null) {
            c.drawCircle(WIDTH - 32f, 34f, 18f, strokePaint(2.2f))
            c.drawText("$speedLimitKmh", WIDTH - 32f, 40f, textPaint(17f, bold = true, mono = true, align = Paint.Align.CENTER))
        }
        c.drawLine(158f, 40f, WIDTH - 58f, 40f, strokePaint(1.5f))

        val urgentAlert = nearestAlertBadge != null &&
            ((nearestAlertDistMeters != null && nearestAlertDistMeters <= 1200) || isSlipperyRisk)
        if (urgentAlert) {
            val dTxt = nearestAlertDistMeters?.let {
                if (it < 1000) " ${it}m" else String.format(" %.1fkm", it / 1000f)
            }.orEmpty()
            c.drawRoundRect(158f, 48f, WIDTH - 18f, 76f, 6f, 6f, fillP)
            val invPaint = textPaint(18f, bold = true, mono = true).apply { color = Color.BLACK }
            c.drawText("⚠ ${nearestAlertBadge?.take(14)}$dTxt", 168f, 68f, invPaint)
            c.drawText(nextTurnHint.take(32), 158f, 112f, textPaint(19f, bold = true))
        } else {
            val radarTail = if (nearestAlertBadge != null && nearestAlertDistMeters != null) {
                val d = if (nearestAlertDistMeters < 1000) "${nearestAlertDistMeters}m"
                else String.format("%.1fkm", nearestAlertDistMeters / 1000f)
                " (${nearestAlertBadge.take(9)} $d)"
            } else ""
            val lines = wrapSimple(nextTurnHint.ifBlank { "Klar til kjøring" } + radarTail, 34)
            lines.take(2).forEachIndexed { i, line ->
                c.drawText(line, 158f, 82f + i * 26f, textPaint(21f, bold = i == 0))
            }
        }
        return bmp
    }

    fun renderTranslatorBmp(
        sourceCode: String,
        targetCode: String,
        original: String,
        translated: String
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2f)
        val dashedP = strokePaint(1.5f).apply {
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        drawCornerReticles(c, lineP)

        c.drawText("OVERSETTER  $sourceCode → $targetCode", 16f, 26f, textPaint(17f, bold = true, mono = true))
        c.drawLine(16f, 34f, WIDTH - 16f, 34f, lineP)

        val transLines = wrapSimple(translated.ifBlank { "Snakk for oversettelse…" }, 36)
        transLines.take(2).forEachIndexed { i, line ->
            c.drawText(line, 16f, 64f + i * 26f, textPaint(24f, bold = true))
        }

        c.drawLine(16f, 98f, WIDTH - 16f, 98f, dashedP)
        c.drawText("ORIG: ${original.take(40)}", 16f, 122f, textPaint(16f, mono = true))
        return bmp
    }

    fun renderStepGuideBmp(
        guideTitle: String,
        stepIndex: Int,
        totalSteps: Int,
        stepText: String,
        timerSecondsLeft: Int
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2f)
        val fillP = fillPaint()
        drawCornerReticles(c, lineP)

        c.drawText("STEG ${stepIndex + 1}/${totalSteps.coerceAtLeast(1)} • ${guideTitle.take(22)}", 16f, 26f, textPaint(17f, bold = true, mono = true))
        if (timerSecondsLeft > 0) {
            val tm = String.format("%02d:%02d", timerSecondsLeft / 60, timerSecondsLeft % 60)
            c.drawRoundRect(WIDTH - 108f, 8f, WIDTH - 14f, 34f, 6f, 6f, lineP)
            c.drawText(tm, WIDTH - 61f, 27f, textPaint(18f, bold = true, mono = true, align = Paint.Align.CENTER))
        }
        c.drawLine(16f, 36f, WIDTH - 16f, 36f, strokePaint(1.5f))

        val lines = wrapSimple(stepText.ifBlank { "Skriv eller si en oppgave på telefonen" }, 38)
        lines.take(2).forEachIndexed { i, line ->
            c.drawText(line, 16f, 68f + i * 27f, textPaint(22f, bold = true))
        }

        // Progress dots bottom-left
        val dots = totalSteps.coerceIn(1, 10)
        for (i in 0 until dots) {
            val dx = 22f + i * 16f
            if (i <= stepIndex) c.drawCircle(dx, 120f, 4.5f, fillP) else c.drawCircle(dx, 120f, 4.5f, lineP)
        }
        c.drawText("Flic 1x: Neste • 2x: Timer/Les", WIDTH - 16f, 124f, textPaint(15f, mono = true, align = Paint.Align.RIGHT))
        return bmp
    }

    fun renderMediaHomeBmp(
        isPlaying: Boolean,
        volumePct: Int,
        sceneName: String,
        statusText: String
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2.2f)
        val fillP = fillPaint()
        drawCornerReticles(c, lineP)

        // Left: Play/Pause vector icon inside circle
        c.drawCircle(56f, 56f, 32f, lineP)
        if (isPlaying) {
            c.drawRect(44f, 42f, 51f, 70f, fillP)
            c.drawRect(61f, 42f, 68f, 70f, fillP)
        } else {
            val play = Path().apply {
                moveTo(47f, 40f)
                lineTo(72f, 56f)
                lineTo(47f, 72f)
                close()
            }
            c.drawPath(play, fillP)
        }
        c.drawText("VOL $volumePct%", 56f, 114f, textPaint(18f, bold = true, mono = true, align = Paint.Align.CENTER))

        // Vertical divider
        c.drawLine(108f, 16f, 108f, HEIGHT - 16f, strokePaint(1.5f))

        // Right: Active scene + status
        c.drawText("MEDIA & SMART-HJEM", 124f, 26f, textPaint(17f, bold = true, mono = true))
        c.drawRoundRect(124f, 38f, WIDTH - 16f, 72f, 8f, 8f, lineP)
        c.drawText("▶ ${sceneName.take(28)}", 136f, 62f, textPaint(21f, bold = true))
        c.drawText(statusText.take(38), 124f, 102f, textPaint(18f))
        c.drawText("Flic 1x: Neste scene • 2x: Kjør / Pause", 124f, 124f, textPaint(15f, mono = true))
        return bmp
    }

    fun renderTvSubtitleBmp(
        sourceBadge: String,
        subtitleText: String,
        originalText: String? = null,
        timeOrSync: String = ""
    ): Bitmap {
        val (bmp, c) = createHudCanvas()
        val lineP = strokePaint(2f)
        drawCornerReticles(c, lineP)

        c.drawText("TV-TEKST • ${sourceBadge.uppercase().take(18)}", 16f, 24f, textPaint(16f, bold = true, mono = true))
        if (timeOrSync.isNotBlank()) {
            c.drawText(timeOrSync.take(16), WIDTH - 16f, 24f, textPaint(16f, mono = true, align = Paint.Align.RIGHT))
        }
        c.drawLine(16f, 32f, WIDTH - 16f, 32f, strokePaint(1.2f))

        val cleanMain = subtitleText.replace("\n", " ").trim().ifBlank { "Venter på TV-undertekst…" }
        val orig = originalText?.replace("\n", " ")?.trim().orEmpty()

        if (orig.isNotBlank() && orig != cleanMain) {
            c.drawText(orig.take(44), 16f, 54f, textPaint(16f, mono = true))
            val lines = wrapSimple(cleanMain, 34)
            lines.take(2).forEachIndexed { i, line ->
                c.drawText(line, WIDTH / 2f, 84f + i * 28f, textPaint(24f, bold = true, align = Paint.Align.CENTER))
            }
        } else {
            val lines = wrapSimple(cleanMain, 34)
            val startY = if (lines.size <= 1) 92f else 74f
            lines.take(2).forEachIndexed { i, line ->
                c.drawText(line, WIDTH / 2f, startY + i * 32f, textPaint(26f, bold = true, align = Paint.Align.CENTER))
            }
        }
        return bmp
    }

    /**
     * Converts a 576x136 Bitmap into a standard 1-bit monochrome Windows BMP ByteArray
     * expected by Even Realities G1 (0x15 image transfer).
     *
     * @param invertPolarity When true (default for Even G1 hardware), bright HUD foreground pixels
     * become bit 0 (illuminated green) and dark background pixels become bit 1 (LED off/transparent).
     */
    fun encodeTo1BitBmp(bitmap: Bitmap, invertPolarity: Boolean = true): ByteArray {
        val scaled = if (bitmap.width == WIDTH && bitmap.height == HEIGHT) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, WIDTH, HEIGHT, false)
        }

        val rowBytes = ((WIDTH + 31) / 32) * 4 // 72 bytes per row
        val pixelDataSize = rowBytes * HEIGHT
        val headerSize = 14 + 40 + 8 // FileHeader(14) + InfoHeader(40) + 2-color palette(8)
        val totalSize = headerSize + pixelDataSize

        val buffer = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)

        // BITMAPFILEHEADER (14 bytes)
        buffer.put('B'.code.toByte())
        buffer.put('M'.code.toByte())
        buffer.putInt(totalSize)
        buffer.putShort(0)
        buffer.putShort(0)
        buffer.putInt(headerSize)

        // BITMAPINFOHEADER (40 bytes)
        buffer.putInt(40)
        buffer.putInt(WIDTH)
        buffer.putInt(HEIGHT) // Bottom-up BMP rows
        buffer.putShort(1)
        buffer.putShort(1) // 1 bpp
        buffer.putInt(0) // BI_RGB
        buffer.putInt(pixelDataSize)
        buffer.putInt(0)
        buffer.putInt(0)
        buffer.putInt(2)
        buffer.putInt(2)

        // Standard Windows ink-on-paper palette: index 0 = Black (0x00000000), index 1 = White (0x00FFFFFF)
        buffer.putInt(0x00000000)
        buffer.putInt(0x00FFFFFF)

        val pixels = IntArray(WIDTH * HEIGHT)
        scaled.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)

        for (y in (HEIGHT - 1) downTo 0) {
            var currentByte = 0
            var bitPos = 7
            var bytesWritten = 0
            for (x in 0 until WIDTH) {
                val px = pixels[y * WIDTH + x]
                val lum = (Color.red(px) * 3 + Color.green(px) * 6 + Color.blue(px)) / 10
                val isForeground = lum > 95
                val bitOn = if (invertPolarity) !isForeground else isForeground
                if (bitOn) {
                    currentByte = currentByte or (1 shl bitPos)
                }
                bitPos--
                if (bitPos < 0) {
                    buffer.put(currentByte.toByte())
                    bytesWritten++
                    currentByte = 0
                    bitPos = 7
                }
            }
            if (bitPos != 7) {
                buffer.put(currentByte.toByte())
                bytesWritten++
            }
            while (bytesWritten < rowBytes) {
                buffer.put(0)
                bytesWritten++
            }
        }
        return buffer.array()
    }

    private fun drawWeatherSymbol(c: Canvas, desc: String, cx: Float, cy: Float, p: Paint) {
        val low = desc.lowercase()
        when {
            "regn" in low || "byger" in low -> {
                c.drawArc(RectF(cx - 18f, cy - 10f, cx + 18f, cy + 8f), 180f, 180f, false, p)
                c.drawLine(cx - 18f, cy, cx + 18f, cy, p)
                c.drawLine(cx - 10f, cy + 8f, cx - 14f, cy + 18f, p)
                c.drawLine(cx, cy + 8f, cx - 4f, cy + 18f, p)
                c.drawLine(cx + 10f, cy + 8f, cx + 6f, cy + 18f, p)
            }
            "sky" in low || "tåke" in low -> {
                c.drawArc(RectF(cx - 20f, cy - 10f, cx + 16f, cy + 10f), 170f, 200f, false, p)
                c.drawLine(cx - 18f, cy + 10f, cx + 18f, cy + 10f, p)
            }
            else -> {
                c.drawCircle(cx, cy, 11f, p)
                for (i in 0 until 8) {
                    val rad = Math.toRadians(i * 45.0)
                    c.drawLine(
                        cx + (cos(rad) * 16f).toFloat(),
                        cy + (sin(rad) * 16f).toFloat(),
                        cx + (cos(rad) * 22f).toFloat(),
                        cy + (sin(rad) * 22f).toFloat(),
                        p
                    )
                }
            }
        }
    }

    private fun drawManeuverArrow(
        c: Canvas,
        symbol: String,
        centerX: Float,
        centerY: Float,
        strokePaint: Paint,
        fillPaint: Paint
    ) {
        val path = Path()
        when (symbol) {
            "↱", "↳" -> {
                path.moveTo(centerX - 20f, centerY + 30f)
                path.lineTo(centerX - 20f, centerY - 6f)
                path.lineTo(centerX + 20f, centerY - 6f)
                c.drawPath(path, strokePaint)
                drawArrowHead(c, centerX + 28f, centerY - 6f, dirX = 1f, dirY = 0f, fillPaint)
            }
            "↰", "↲" -> {
                path.moveTo(centerX + 20f, centerY + 30f)
                path.lineTo(centerX + 20f, centerY - 6f)
                path.lineTo(centerX - 20f, centerY - 6f)
                c.drawPath(path, strokePaint)
                drawArrowHead(c, centerX - 28f, centerY - 6f, dirX = -1f, dirY = 0f, fillPaint)
            }
            "↗" -> {
                path.moveTo(centerX - 18f, centerY + 24f)
                path.lineTo(centerX + 16f, centerY - 16f)
                c.drawPath(path, strokePaint)
                drawArrowHead(c, centerX + 24f, centerY - 24f, dirX = 0.7f, dirY = -0.7f, fillPaint)
            }
            "↖" -> {
                path.moveTo(centerX + 18f, centerY + 24f)
                path.lineTo(centerX - 16f, centerY - 16f)
                c.drawPath(path, strokePaint)
                drawArrowHead(c, centerX - 24f, centerY - 24f, dirX = -0.7f, dirY = -0.7f, fillPaint)
            }
            "⟳" -> {
                c.drawCircle(centerX, centerY, 21f, strokePaint)
                drawArrowHead(c, centerX + 21f, centerY - 6f, dirX = 0f, dirY = -1f, fillPaint)
            }
            "↺" -> {
                path.moveTo(centerX + 18f, centerY + 26f)
                path.lineTo(centerX + 18f, centerY - 12f)
                path.lineTo(centerX - 16f, centerY - 12f)
                path.lineTo(centerX - 16f, centerY + 14f)
                c.drawPath(path, strokePaint)
                drawArrowHead(c, centerX - 16f, centerY + 26f, dirX = 0f, dirY = 1f, fillPaint)
            }
            "⚑" -> {
                c.drawLine(centerX - 16f, centerY + 30f, centerX - 16f, centerY - 28f, strokePaint)
                val flag = Path().apply {
                    moveTo(centerX - 16f, centerY - 28f)
                    lineTo(centerX + 24f, centerY - 14f)
                    lineTo(centerX - 16f, centerY)
                    close()
                }
                c.drawPath(flag, fillPaint)
            }
            else -> {
                c.drawLine(centerX, centerY + 30f, centerX, centerY - 20f, strokePaint)
                drawArrowHead(c, centerX, centerY - 30f, dirX = 0f, dirY = -1f, fillPaint)
            }
        }
    }

    private fun drawArrowHead(c: Canvas, tipX: Float, tipY: Float, dirX: Float, dirY: Float, paint: Paint) {
        val size = 18f
        val perpX = -dirY
        val perpY = dirX
        val baseX = tipX - dirX * size
        val baseY = tipY - dirY * size
        val head = Path().apply {
            moveTo(tipX, tipY)
            lineTo(baseX + perpX * (size * 0.72f), baseY + perpY * (size * 0.72f))
            lineTo(baseX - perpX * (size * 0.72f), baseY - perpY * (size * 0.72f))
            close()
        }
        c.drawPath(head, paint)
    }

    private fun headingToCardinal(deg: Float): String {
        val dirs = listOf("N", "NØ", "Ø", "SØ", "S", "SV", "V", "NV")
        val idx = (((deg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    private fun wrapSimple(text: String, maxCols: Int): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var cur = StringBuilder()
        for (w in words) {
            if (cur.length + w.length + 1 > maxCols && cur.isNotEmpty()) {
                lines.add(cur.toString())
                cur = StringBuilder(w)
            } else {
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(w)
            }
        }
        if (cur.isNotEmpty()) lines.add(cur.toString())
        return lines
    }
}
