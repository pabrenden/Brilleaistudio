package com.example.hardware

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.data.CalendarEventItem
import com.example.data.TotpAccount
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object EpubAndCalendarHelper {

    fun hasCalendarPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun queryUpcomingCalendarEvents(context: Context): List<CalendarEventItem> {
        if (!hasCalendarPermission(context)) return emptyList()
        val now = System.currentTimeMillis()
        val endWindow = now + 24L * 3600L * 1000L
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, now - 30L * 60_000L)
        ContentUris.appendId(uriBuilder, endWindow)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val list = mutableListOf<CalendarEventItem>()
        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && list.size < 15) {
                    val id = cursor.getLong(0)
                    val title = cursor.getString(1).orEmpty().ifBlank { "Avtale" }
                    val loc = cursor.getString(2).orEmpty()
                    val begin = cursor.getLong(3)
                    val end = cursor.getLong(4)
                    val allDay = cursor.getInt(5) == 1
                    val minsUntil = ((begin - now) / 60_000L).toInt()
                    val range = if (allDay) "Hele dagen" else "${timeFmt.format(Date(begin))}–${timeFmt.format(Date(end))}"
                    list.add(
                        CalendarEventItem(
                            id = id,
                            title = title,
                            location = loc,
                            startMs = begin,
                            endMs = end,
                            timeRangeLabel = range,
                            minutesUntilStart = minsUntil,
                            isAllDay = allDay
                        )
                    )
                }
            }
        }
        return list
    }

    /**
     * Parses .EPUB (ZIP + OPF spine + XHTML chapters) or plain .TXT into clean readable pages for G1.
     */
    fun readBookFromUri(context: Context, uri: Uri, displayName: String): Pair<String, List<String>> {
        val lower = displayName.lowercase()
        val fullText = if (lower.endsWith(".epub")) {
            extractEpubText(context, uri)
        } else {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        }
        val title = displayName.substringBeforeLast(".").ifBlank { "Bok" }
        val pages = paginateForGlasses(fullText.ifBlank { "Fant ingen lesbar tekst i $displayName." }, 145)
        return title to pages
    }

    private fun extractEpubText(context: Context, uri: Uri): String {
        val entries = LinkedHashMap<String, String>()
        var opfContent = ""
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        val lower = name.lowercase()
                        if (lower.endsWith(".opf") || lower.endsWith(".html") || lower.endsWith(".xhtml") || lower.endsWith(".htm")) {
                            val content = zip.bufferedReader().readText()
                            if (lower.endsWith(".opf")) {
                                opfContent = content
                            } else {
                                entries[name] = content
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        val orderedKeys = if (opfContent.isNotBlank()) orderChaptersByOpf(opfContent, entries.keys) else entries.keys.toList()
        val sb = StringBuilder()
        for (key in orderedKeys.take(25)) {
            val html = entries[key].orEmpty()
            val cleaned = cleanHtmlText(html)
            if (cleaned.isNotBlank()) {
                sb.append(cleaned).append(" ")
            }
            if (sb.length > 60_000) break
        }
        return sb.toString().trim()
    }

    private fun orderChaptersByOpf(opfXml: String, availableKeys: Set<String>): List<String> {
        val manifest = HashMap<String, String>()
        val spineIds = mutableListOf<String>()
        runCatching {
            val p = XmlPullParserFactory.newInstance().newPullParser()
            p.setInput(StringReader(opfXml))
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    when (p.name.lowercase()) {
                        "item" -> {
                            val id = p.getAttributeValue(null, "id").orEmpty()
                            val href = p.getAttributeValue(null, "href").orEmpty()
                            if (id.isNotBlank() && href.isNotBlank()) manifest[id] = href
                        }
                        "itemref" -> {
                            val idref = p.getAttributeValue(null, "idref").orEmpty()
                            if (idref.isNotBlank()) spineIds.add(idref)
                        }
                    }
                }
                ev = p.next()
            }
        }
        val ordered = spineIds.mapNotNull { id ->
            val href = manifest[id] ?: return@mapNotNull null
            availableKeys.firstOrNull { it.endsWith(href) || it == href }
        }
        return if (ordered.isNotEmpty()) ordered else availableKeys.toList()
    }

    private fun cleanHtmlText(html: String): String {
        return html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun paginateForGlasses(text: String, charsPerPage: Int = 145): List<String> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return listOf("")
        val words = clean.split(" ")
        val pages = mutableListOf<String>()
        var cur = StringBuilder()
        for (w in words) {
            if (cur.length + w.length + 1 > charsPerPage && cur.isNotEmpty()) {
                pages.add(cur.toString().trim())
                cur = StringBuilder(w)
            } else {
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(w)
            }
        }
        if (cur.isNotEmpty()) pages.add(cur.toString().trim())
        return pages
    }
}

object TotpGenerator {

    fun generateCode(account: TotpAccount, nowMs: Long = System.currentTimeMillis()): Pair<String, Int> {
        val period = account.periodSec.coerceAtLeast(15)
        val epochSec = nowMs / 1000L
        val counter = epochSec / period
        val secondsRemaining = (period - (epochSec % period)).toInt()

        val keyBytes = decodeBase32(account.secretBase32)
        if (keyBytes.isEmpty()) return "------" to secondsRemaining

        val code = runCatching {
            val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
            val mac = Mac.getInstance("HmacSHA1")
            mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
            val hash = mac.doFinal(counterBytes)
            val offset = hash[hash.size - 1].toInt() and 0x0F
            val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            val digits = account.digits.coerceIn(6, 8)
            var mod = 1
            repeat(digits) { mod *= 10 }
            val otp = binary % mod
            otp.toString().padStart(digits, '0')
        }.getOrDefault("------")

        return code to secondsRemaining
    }

    fun parseOtpAuthUri(rawUri: String): TotpAccount? {
        val uri = Uri.parse(rawUri.trim())
        if (!uri.scheme.equals("otpauth", ignoreCase = true)) return null
        val secret = uri.getQueryParameter("secret")?.trim()?.uppercase().orEmpty()
        if (secret.isBlank()) return null
        val label = uri.path?.trimStart('/').orEmpty()
        val issuer = uri.getQueryParameter("issuer")
            ?: label.substringBefore(":", "2FA")
        val accountName = label.substringAfter(":", label).ifBlank { "Konto" }
        val digits = uri.getQueryParameter("digits")?.toIntOrNull()?.coerceIn(6, 8) ?: 6
        val period = uri.getQueryParameter("period")?.toIntOrNull()?.coerceIn(15, 60) ?: 30
        return TotpAccount(
            id = "totp_${System.currentTimeMillis()}",
            issuer = issuer.ifBlank { "2FA" },
            accountName = accountName,
            secretBase32 = secret,
            digits = digits,
            periodSec = period
        )
    }

    private fun decodeBase32(input: String): ByteArray {
        val clean = input.uppercase().filter { it in 'A'..'Z' || it in '2'..'7' }
        if (clean.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (c in clean) {
            val value = if (c in 'A'..'Z') c - 'A' else c - '2' + 26
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}
