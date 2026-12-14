package com.example.hardware

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import com.example.data.TransitDeparture
import java.util.Locale

/**
 * Additional 576x136 transparent-lens 1-bit BMP renderers for all new LensLink features.
 */
object EvenG1MoreGraphics {

    fun renderGlanceBmp(
        clockText: String,
        dateText: String,
        phoneBatPct: Int,
        g1LeftBatPct: Int?,
        g1RightBatPct: Int?,
        weatherLine: String,
        powerLine: String,
        nextEventLine: String,
        unreadNotifs: Int
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(1.8f)
        EvenG1Graphics.drawCornerReticles(c, lineP)

        // Top-left big clock
        c.drawText(clockText, 16f, 44f, EvenG1Graphics.textPaint(42f, bold = true, mono = true))
        c.drawText(dateText, 16f, 68f, EvenG1Graphics.textPaint(17f, mono = true))

        // Top-right battery chips
        val lBat = g1LeftBatPct?.let { "$it%" } ?: "--"
        val rBat = g1RightBatPct?.let { "$it%" } ?: "--"
        c.drawText(
            "MOB:$phoneBatPct%  G1 L:$lBat R:$rBat",
            EvenG1Graphics.WIDTH - 16f,
            26f,
            EvenG1Graphics.textPaint(16f, bold = true, mono = true, align = Paint.Align.RIGHT)
        )
        c.drawText(
            "$weatherLine  •  $powerLine",
            EvenG1Graphics.WIDTH - 16f,
            54f,
            EvenG1Graphics.textPaint(18f, bold = true, align = Paint.Align.RIGHT)
        )

        c.drawLine(16f, 80f, EvenG1Graphics.WIDTH - 16f, 80f, lineP)
        c.drawText(
            nextEventLine.take(36),
            16f,
            106f,
            EvenG1Graphics.textPaint(20f, bold = true)
        )
        c.drawText(
            "VARSLER: $unreadNotifs uleste  •  Flic 1x: Oppdater",
            16f,
            126f,
            EvenG1Graphics.textPaint(15f, mono = true)
        )
        return bmp
    }

    fun renderTransitBmp(
        stopName: String,
        departures: List<TransitDeparture>,
        updatedAt: String
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(1.8f)
        EvenG1Graphics.drawCornerReticles(c, lineP)

        c.drawText("ENTUR • ${stopName.uppercase().take(24)}", 16f, 25f, EvenG1Graphics.textPaint(17f, bold = true, mono = true))
        c.drawText(updatedAt, EvenG1Graphics.WIDTH - 16f, 25f, EvenG1Graphics.textPaint(16f, mono = true, align = Paint.Align.RIGHT))
        c.drawLine(16f, 33f, EvenG1Graphics.WIDTH - 16f, 33f, lineP)

        if (departures.isEmpty()) {
            c.drawText("Ingen kommende avganger funnet", 16f, 78f, EvenG1Graphics.textPaint(22f))
        } else {
            departures.take(3).forEachIndexed { idx, d ->
                val y = 60f + idx * 29f
                val badge = d.lineCode.take(5)
                c.drawRoundRect(16f, y - 20f, 78f, y + 5f, 5f, 5f, lineP)
                c.drawText(badge, 47f, y - 1f, EvenG1Graphics.textPaint(17f, bold = true, mono = true, align = Paint.Align.CENTER))
                c.drawText(d.destination.take(24), 90f, y, EvenG1Graphics.textPaint(20f, bold = idx == 0))
                val minTxt = if (d.minutesUntil <= 0) "NÅ" else "${d.minutesUntil} min"
                c.drawText(
                    if (d.isRealtime) "● $minTxt" else d.expectedTimeLabel,
                    EvenG1Graphics.WIDTH - 16f,
                    y,
                    EvenG1Graphics.textPaint(19f, bold = true, mono = true, align = Paint.Align.RIGHT)
                )
            }
        }
        return bmp
    }

    fun renderPowerStocksBmp(
        regionCode: String,
        currentOre: Double?,
        nextOre: Double?,
        stockLines: List<String>
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(1.8f)
        EvenG1Graphics.drawCornerReticles(c, lineP)

        c.drawText("STRØM ($regionCode)", 16f, 26f, EvenG1Graphics.textPaint(16f, bold = true, mono = true))
        val curStr = currentOre?.let { String.format(Locale.US, "%.0f øre", it) } ?: "-- øre"
        c.drawText(curStr, 16f, 70f, EvenG1Graphics.textPaint(34f, bold = true))
        val nxtStr = nextOre?.let { String.format(Locale.US, "Neste: %.0f øre/kWh", it) } ?: "inkl. mva"
        c.drawText(nxtStr, 16f, 104f, EvenG1Graphics.textPaint(17f, mono = true))

        c.drawLine(240f, 16f, 240f, EvenG1Graphics.HEIGHT - 16f, lineP)
        c.drawText("AKSJER / VALUTA", 256f, 26f, EvenG1Graphics.textPaint(16f, bold = true, mono = true))
        stockLines.take(3).forEachIndexed { i, line ->
            c.drawText(line.take(26), 256f, 58f + i * 28f, EvenG1Graphics.textPaint(19f, bold = i == 0, mono = true))
        }
        return bmp
    }

    fun renderFitnessBmp(
        elapsedSec: Long,
        steps: Int,
        distanceMeters: Float,
        pace: String,
        speedKmh: Float
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(2f)
        EvenG1Graphics.drawCornerReticles(c, lineP)

        val t = String.format(Locale.US, "%02d:%02d", elapsedSec / 60, elapsedSec % 60)
        val km = String.format(Locale.US, "%.2f km", distanceMeters / 1000f)

        c.drawText("LØPING / TRENING", 16f, 26f, EvenG1Graphics.textPaint(16f, bold = true, mono = true))
        c.drawText("SKRITT: $steps", EvenG1Graphics.WIDTH - 16f, 26f, EvenG1Graphics.textPaint(17f, bold = true, mono = true, align = Paint.Align.RIGHT))
        c.drawLine(16f, 34f, EvenG1Graphics.WIDTH - 16f, 34f, lineP)

        c.drawText(t, 16f, 84f, EvenG1Graphics.textPaint(42f, bold = true, mono = true))
        c.drawText(km, 220f, 74f, EvenG1Graphics.textPaint(28f, bold = true))
        c.drawText("$pace /km", 400f, 74f, EvenG1Graphics.textPaint(26f, bold = true, mono = true))
        c.drawText(
            String.format(Locale.US, "Fart %.1f km/t • Flic 1x: Ny runde", speedKmh),
            16f,
            120f,
            EvenG1Graphics.textPaint(16f, mono = true)
        )
        return bmp
    }

    fun renderTunerMetronomeBmp(
        noteName: String,
        freqHz: Float,
        cents: Int,
        bpm: Int,
        beat: Int,
        beatsPerBar: Int
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(2f)
        val fillP = EvenG1Graphics.fillPaint()
        EvenG1Graphics.drawCornerReticles(c, lineP)

        // Left: Guitar Tuner
        c.drawText("GITARSTEMMER", 16f, 24f, EvenG1Graphics.textPaint(15f, bold = true, mono = true))
        c.drawText(noteName, 16f, 76f, EvenG1Graphics.textPaint(44f, bold = true, mono = true))
        c.drawText(
            if (freqHz > 0f) String.format(Locale.US, "%.1f Hz (%+dc)", freqHz, cents) else "Spill en streng…",
            116f,
            64f,
            EvenG1Graphics.textPaint(18f, mono = true)
        )
        // Needle gauge bar
        c.drawLine(16f, 108f, 310f, 108f, lineP)
        c.drawLine(163f, 96f, 163f, 120f, EvenG1Graphics.strokePaint(2.6f))
        val needleX = (163f + (cents.coerceIn(-50, 50) / 50f) * 135f)
        c.drawCircle(needleX, 108f, 6.5f, fillP)

        // Right: Visual Metronome
        c.drawLine(334f, 14f, 334f, EvenG1Graphics.HEIGHT - 14f, lineP)
        c.drawText("METRONOM $bpm BPM", 352f, 26f, EvenG1Graphics.textPaint(16f, bold = true, mono = true))
        for (i in 1..beatsPerBar) {
            val bx = 368f + (i - 1) * 44f
            if (i == beat) {
                c.drawCircle(bx, 82f, 15f, fillP)
            } else {
                c.drawCircle(bx, 82f, 13f, lineP)
            }
        }
        return bmp
    }

    fun renderNoiseMonitorBmp(
        currentDb: Int,
        thresholdDb: Int,
        peakDb: Int,
        alertTriggered: Boolean
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(2.2f)
        val fillP = EvenG1Graphics.fillPaint()
        EvenG1Graphics.drawCornerReticles(c, lineP)

        val header = if (alertTriggered) "⚠ STØYVARSEL! GRENSE BRUTT" else "STØY- & BABYMONITOR"
        c.drawText(header, 16f, 26f, EvenG1Graphics.textPaint(18f, bold = true, mono = true))
        c.drawText("$currentDb dB", 16f, 84f, EvenG1Graphics.textPaint(48f, bold = true, mono = true))
        c.drawText(
            "Grense: $thresholdDb dB • Topp: $peakDb dB",
            220f,
            72f,
            EvenG1Graphics.textPaint(20f, mono = true)
        )

        val frac = ((currentDb - 30f) / 70f).coerceIn(0f, 1f)
        c.drawRoundRect(16f, 102f, EvenG1Graphics.WIDTH - 16f, 120f, 6f, 6f, lineP)
        val barW = ((EvenG1Graphics.WIDTH - 36f) * frac).coerceAtLeast(4f)
        c.drawRect(18f, 104f, 18f + barW, 118f, fillP)
        return bmp
    }

    fun renderTotpBmp(
        issuer: String,
        accountName: String,
        code: String,
        secondsLeft: Int,
        periodSec: Int
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(2f)
        val fillP = EvenG1Graphics.fillPaint()
        EvenG1Graphics.drawCornerReticles(c, lineP)

        c.drawText("2FA • ${issuer.uppercase().take(20)}", 16f, 26f, EvenG1Graphics.textPaint(17f, bold = true, mono = true))
        c.drawText("${secondsLeft}s", EvenG1Graphics.WIDTH - 16f, 26f, EvenG1Graphics.textPaint(18f, bold = true, mono = true, align = Paint.Align.RIGHT))
        c.drawText(accountName.take(26), 16f, 52f, EvenG1Graphics.textPaint(17f))

        val spaced = if (code.length == 6) "${code.substring(0, 3)} ${code.substring(3)}" else code
        c.drawText(spaced, EvenG1Graphics.WIDTH / 2f, 102f, EvenG1Graphics.textPaint(46f, bold = true, mono = true, align = Paint.Align.CENTER))

        val frac = (secondsLeft.toFloat() / periodSec.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        c.drawRect(16f, 116f, EvenG1Graphics.WIDTH - 16f, 124f, lineP)
        c.drawRect(18f, 118f, 18f + ((EvenG1Graphics.WIDTH - 36f) * frac), 122f, fillP)
        return bmp
    }

    fun renderChessBmp(
        board: List<String>,
        lastMoveText: String,
        statusText: String
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(1.5f)
        val fillP = EvenG1Graphics.fillPaint()

        // Left: Crisp 8x8 pixel chessboard (16px x 16px squares = 128x128)
        val startX = 10f
        val startY = 4f
        val cell = 16f
        c.drawRect(startX, startY, startX + cell * 8, startY + cell * 8, lineP)
        val pieceP = EvenG1Graphics.textPaint(13f, bold = true, mono = true, align = Paint.Align.CENTER)
        val darkSqP = EvenG1Graphics.textPaint(13f, bold = true, mono = true, align = Paint.Align.CENTER)

        for (r in 0..7) {
            for (col in 0..7) {
                val x = startX + col * cell
                val y = startY + r * cell
                val dark = (r + col) % 2 == 1
                if (dark) {
                    c.drawRect(x + 1f, y + 1f, x + cell - 1f, y + cell - 1f, lineP)
                }
                val ch = board.getOrNull(r)?.getOrNull(col) ?: '.'
                if (ch != '.') {
                    val sym = ch.toString()
                    c.drawText(sym, x + cell / 2f, y + cell - 3f, if (dark) darkSqP else pieceP)
                }
            }
        }

        // Right: Game info
        c.drawText("BRILLE-SJAKK MOT AI", 156f, 26f, EvenG1Graphics.textPaint(18f, bold = true, mono = true))
        c.drawLine(156f, 34f, EvenG1Graphics.WIDTH - 14f, 34f, lineP)
        c.drawText(lastMoveText.take(28), 156f, 66f, EvenG1Graphics.textPaint(23f, bold = true))
        c.drawText(statusText.take(36), 156f, 98f, EvenG1Graphics.textPaint(18f))
        c.drawText("Flic 1x: Snakk trekk (e2 e4) • 2x: AI/Ny", 156f, 124f, EvenG1Graphics.textPaint(14f, mono = true))
        val _unused = fillP
        return bmp
    }

    fun renderFlappyG1Bmp(
        birdY: Float,
        pipeX: Float,
        gapCenterY: Float,
        score: Int,
        gameOver: Boolean
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(2.2f)
        val fillP = EvenG1Graphics.fillPaint()
        EvenG1Graphics.drawCornerReticles(c, lineP)

        val bx = 92f
        val by = 18f + (birdY.coerceIn(0f, 1f) * 100f)
        c.drawCircle(bx, by, 10f, fillP)
        c.drawLine(bx + 8f, by, bx + 16f, by + 2f, lineP)

        val px = 40f + pipeX.coerceIn(0f, 1f) * (EvenG1Graphics.WIDTH - 60f)
        val gapY = 28f + gapCenterY.coerceIn(0.2f, 0.8f) * 80f
        val halfGap = 24f
        c.drawRect(px, 6f, px + 24f, (gapY - halfGap).coerceAtLeast(10f), lineP)
        c.drawRect(px, (gapY + halfGap).coerceAtMost(EvenG1Graphics.HEIGHT - 10f), px + 24f, EvenG1Graphics.HEIGHT - 6f, lineP)

        c.drawText("FLAPPY G1  •  SCORE $score", 16f, 24f, EvenG1Graphics.textPaint(17f, bold = true, mono = true))
        if (gameOver) {
            c.drawRoundRect(150f, 46f, EvenG1Graphics.WIDTH - 150f, 88f, 8f, 8f, lineP)
            c.drawText("KRÆSJ! Flic 1x = Prøv igjen", EvenG1Graphics.WIDTH / 2f, 74f, EvenG1Graphics.textPaint(20f, bold = true, align = Paint.Align.CENTER))
        }
        return bmp
    }

    fun renderRoadAlertBmp(
        speedKmh: Int,
        speedLimitKmh: Int?,
        alertBadge: String,
        alertTitle: String,
        distanceMeters: Int?,
        roadTempC: Double?,
        isWarning: Boolean
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(2.0f)
        val fillP = EvenG1Graphics.fillPaint()
        EvenG1Graphics.drawCornerReticles(c, lineP)

        // Left pane: Speed limit circle + live GPS speed
        val cx = 66f
        val cy = 50f
        c.drawCircle(cx, cy, 34f, EvenG1Graphics.strokePaint(2.6f))
        c.drawCircle(cx, cy, 29f, EvenG1Graphics.strokePaint(1.2f))
        val limitText = speedLimitKmh?.toString() ?: "--"
        c.drawText(
            limitText,
            cx,
            cy + 12f,
            EvenG1Graphics.textPaint(32f, bold = true, mono = true, align = Paint.Align.CENTER)
        )
        c.drawText(
            "FART $speedKmh km/t",
            cx,
            116f,
            EvenG1Graphics.textPaint(15f, bold = true, mono = true, align = Paint.Align.CENTER)
        )

        c.drawLine(132f, 14f, 132f, EvenG1Graphics.HEIGHT - 14f, lineP)

        // Right pane: Active road alert or radar status
        if (isWarning) {
            // Warning triangle icon
            val tri = android.graphics.Path().apply {
                moveTo(164f, 20f)
                lineTo(146f, 52f)
                lineTo(182f, 52f)
                close()
            }
            c.drawPath(tri, EvenG1Graphics.strokePaint(2.2f))
            c.drawText("!", 164f, 48f, EvenG1Graphics.textPaint(20f, bold = true, mono = true, align = Paint.Align.CENTER))

            c.drawRoundRect(192f, 20f, 346f, 50f, 6f, 6f, fillP)
            val badgePaint = EvenG1Graphics.textPaint(16f, bold = true, mono = true, align = Paint.Align.CENTER).apply {
                color = android.graphics.Color.BLACK
            }
            c.drawText(alertBadge.take(12), 269f, 41f, badgePaint)
        } else {
            c.drawText("VEGVESEN RADAR", 148f, 42f, EvenG1Graphics.textPaint(18f, bold = true, mono = true))
        }

        val distStr = when {
            distanceMeters == null -> ""
            distanceMeters < 1000 -> "${distanceMeters} m"
            else -> String.format(Locale.US, "%.1f km", distanceMeters / 1000f)
        }
        if (distStr.isNotEmpty()) {
            c.drawText(
                distStr,
                EvenG1Graphics.WIDTH - 16f,
                46f,
                EvenG1Graphics.textPaint(30f, bold = true, mono = true, align = Paint.Align.RIGHT)
            )
        }

        c.drawText(
            alertTitle.take(32),
            148f,
            84f,
            EvenG1Graphics.textPaint(22f, bold = true)
        )

        val tempStr = roadTempC?.let { String.format(Locale.US, "Temp %.1f°C", it) } ?: "Temp --"
        c.drawText(
            "$tempStr  •  NVDB + DATEX",
            148f,
            116f,
            EvenG1Graphics.textPaint(15f, mono = true)
        )
        return bmp
    }

    /**
     * Even Realities G2 "Conversate" inspired HUD for Even G1 576x136 transparent waveguide.
     * Supports live AI Cue cards (Begrep, Bio, Forslag, Svar, Fakta, Stand-up),
     * live captions/translation overlay, and session timer.
     */
    fun renderConversateBmp(
        cueBadge: String,
        cueHeadline: String,
        cueBody: String,
        liveCaption: String,
        translatedCaption: String?,
        durationLabel: String,
        isListening: Boolean,
        proMode: Boolean
    ): Bitmap {
        val (bmp, c) = EvenG1Graphics.createHudCanvas()
        val lineP = EvenG1Graphics.strokePaint(1.8f)
        val fillP = EvenG1Graphics.fillPaint()
        EvenG1Graphics.drawCornerReticles(c, lineP)

        // Header bar: CONVERSATE badge + Cue Category pill + Session timer
        val modeHeader = if (proMode) "CONVERSATE PRO" else "CONVERSATE"
        c.drawText(modeHeader, 14f, 23f, EvenG1Graphics.textPaint(16f, bold = true, mono = true))

        val pillText = cueBadge.ifBlank { if (isListening) "LIVE" else "PAUSE" }.uppercase().take(10)
        c.drawRoundRect(184f, 7f, 292f, 28f, 6f, 6f, fillP)
        val invPaint = EvenG1Graphics.textPaint(14f, bold = true, mono = true, align = Paint.Align.CENTER).apply {
            color = android.graphics.Color.BLACK
        }
        c.drawText(pillText, 238f, 22f, invPaint)

        val statusRight = buildString {
            if (isListening) append("● ")
            append(durationLabel.ifBlank { "00:00" })
        }
        c.drawText(
            statusRight,
            EvenG1Graphics.WIDTH - 14f,
            23f,
            EvenG1Graphics.textPaint(16f, bold = true, mono = true, align = Paint.Align.RIGHT)
        )
        c.drawLine(14f, 32f, EvenG1Graphics.WIDTH - 14f, 32f, EvenG1Graphics.strokePaint(1.3f))

        val hasCue = cueBody.isNotBlank()
        if (hasCue) {
            val head = cueHeadline.trim()
            if (head.isNotBlank()) {
                c.drawText(head.take(36), 14f, 52f, EvenG1Graphics.textPaint(18f, bold = true))
                val lines = wrapLines(cueBody, 45)
                lines.take(2).forEachIndexed { idx, line ->
                    c.drawText(line, 14f, 76f + idx * 22f, EvenG1Graphics.textPaint(18f))
                }
            } else {
                val lines = wrapLines(cueBody, 45)
                lines.take(3).forEachIndexed { idx, line ->
                    c.drawText(line, 14f, 54f + idx * 22f, EvenG1Graphics.textPaint(18f, bold = idx == 0))
                }
            }
            // Subtle bottom whisper caption strip
            c.drawLine(14f, 106f, EvenG1Graphics.WIDTH - 14f, 106f, EvenG1Graphics.strokePaint(1.0f))
            val ticker = (translatedCaption?.takeIf { it.isNotBlank() } ?: liveCaption).ifBlank {
                "1x Cue nå • 2x Avslutt & Oppsummer"
            }
            c.drawText("▶ ${ticker.take(48)}", 14f, 125f, EvenG1Graphics.textPaint(15f, mono = true))
        } else {
            // Pure live captions / translation display
            val mainTxt = translatedCaption?.takeIf { it.isNotBlank() }
                ?: liveCaption.ifBlank { "Lytter til samtalen… snakk naturlig" }
            if (!translatedCaption.isNullOrBlank() && liveCaption.isNotBlank()) {
                c.drawText(liveCaption.take(48), 14f, 51f, EvenG1Graphics.textPaint(15f, mono = true))
                val lines = wrapLines(translatedCaption, 38)
                lines.take(2).forEachIndexed { idx, line ->
                    c.drawText(line, 14f, 77f + idx * 25f, EvenG1Graphics.textPaint(21f, bold = true))
                }
            } else {
                val lines = wrapLines(mainTxt, 38)
                lines.take(2).forEachIndexed { idx, line ->
                    c.drawText(line, 14f, 64f + idx * 27f, EvenG1Graphics.textPaint(22f, bold = true))
                }
            }
            c.drawLine(14f, 108f, EvenG1Graphics.WIDTH - 14f, 108f, EvenG1Graphics.strokePaint(1.0f))
            c.drawText(
                "1x Nytt AI Cue / Begrep  •  2x Avslutt & Sammendrag",
                14f,
                126f,
                EvenG1Graphics.textPaint(14f, mono = true)
            )
        }
        return bmp
    }

    private fun wrapLines(text: String, maxCols: Int): List<String> {
        val clean = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        val words = clean.split(" ")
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
