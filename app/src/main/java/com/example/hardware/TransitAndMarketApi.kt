package com.example.hardware

import com.example.data.PowerPriceRegion
import com.example.data.PowerPriceSnapshot
import com.example.data.ReaderFeedPreset
import com.example.data.RssArticleItem
import com.example.data.StockQuoteItem
import com.example.data.TransitDeparture
import com.example.data.TransitStopResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object TransitAndMarketApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    val defaultRssPresets = listOf(
        ReaderFeedPreset("nrk", "NRK Toppsaker", "https://www.nrk.no/toppsaker.rss"),
        ReaderFeedPreset("vg", "VG Nyheter", "https://www.vg.no/rss/feed"),
        ReaderFeedPreset("tu", "Teknisk Ukeblad", "https://www.tu.no/rss"),
        ReaderFeedPreset("hacker", "Hacker News", "https://hnrss.org/frontpage")
    )

    // --- 1. Entur Sanntid Departures ---
    suspend fun fetchNearestEnturDepartures(
        lat: Double,
        lon: Double,
        searchStopQuery: String = ""
    ): TransitStopResult = withContext(Dispatchers.IO) {
        try {
            val stopPair: Triple<String, String, Int> = if (searchStopQuery.isNotBlank()) {
                val enc = URLEncoder.encode(searchStopQuery.trim(), "UTF-8")
                val geoReq = Request.Builder()
                    .url("https://api.entur.io/geocoder/v1/autocomplete?text=$enc&layers=venue&size=1&lang=no")
                    .header("ET-Client-Name", "aistudio-lenslink")
                    .build()
                client.newCall(geoReq).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Entur søk HTTP ${resp.code}")
                    val features = JSONObject(resp.body?.string().orEmpty()).optJSONArray("features")
                    if (features == null || features.length() == 0) {
                        throw IllegalStateException("Fant ingen holdeplass for «$searchStopQuery»")
                    }
                    val f = features.getJSONObject(0)
                    val props = f.getJSONObject("properties")
                    Triple(props.getString("id"), props.optString("label", searchStopQuery), 0)
                }
            } else {
                val revReq = Request.Builder()
                    .url("https://api.entur.io/geocoder/v1/reverse?point.lat=$lat&point.lon=$lon&size=1&layers=venue")
                    .header("ET-Client-Name", "aistudio-lenslink")
                    .build()
                client.newCall(revReq).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Entur GPS-oppslag HTTP ${resp.code}")
                    val features = JSONObject(resp.body?.string().orEmpty()).optJSONArray("features")
                    if (features == null || features.length() == 0) {
                        throw IllegalStateException("Fant ingen holdeplass nær deg")
                    }
                    val props = features.getJSONObject(0).getJSONObject("properties")
                    val distKm = props.optDouble("distance", 0.0)
                    Triple(props.getString("id"), props.optString("name", "Nærmeste stopp"), (distKm * 1000).toInt())
                }
            }

            val (stopId, stopName, distMeters) = stopPair
            val graphql = """
                {
                  stopPlace(id: "$stopId") {
                    id
                    name
                    estimatedCalls(timeRange: 7200, numberOfDepartures: 10) {
                      realtime
                      aimedDepartureTime
                      expectedDepartureTime
                      quay { publicCode }
                      destinationDisplay { frontText }
                      serviceJourney {
                        line {
                          publicCode
                          transportMode
                        }
                      }
                    }
                  }
                }
            """.trimIndent()

            val body = JSONObject().put("query", graphql).toString()
            val gqlReq = Request.Builder()
                .url("https://api.entur.io/journey-planner/v3/graphql")
                .header("ET-Client-Name", "aistudio-lenslink")
                .post(body.toRequestBody(jsonType))
                .build()

            client.newCall(gqlReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Entur GraphQL HTTP ${resp.code}")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                val sp = data?.optJSONObject("stopPlace")
                val resolvedName = sp?.optString("name").orEmpty().ifBlank { stopName }
                val calls = sp?.optJSONArray("estimatedCalls") ?: JSONArray()
                val nowMs = System.currentTimeMillis()
                val list = mutableListOf<TransitDeparture>()
                for (i in 0 until calls.length()) {
                    val c = calls.getJSONObject(i)
                    val expStr = c.optString("expectedDepartureTime")
                    val expMs = parseIso8601Ms(expStr)
                    val mins = (((expMs - nowMs) / 60_000L).toInt()).coerceAtLeast(0)
                    val line = c.optJSONObject("serviceJourney")?.optJSONObject("line")
                    val code = line?.optString("publicCode").orEmpty().ifBlank { "?" }
                    val mode = line?.optString("transportMode").orEmpty()
                    val dest = c.optJSONObject("destinationDisplay")?.optString("frontText").orEmpty()
                    val platform = c.optJSONObject("quay")?.optString("publicCode").orEmpty()
                    list.add(
                        TransitDeparture(
                            lineCode = code,
                            destination = dest.ifBlank { "Avgång" },
                            transportMode = mode,
                            minutesUntil = mins,
                            expectedTimeLabel = if (expMs > 0) timeFmt.format(Date(expMs)) else "--:--",
                            isRealtime = c.optBoolean("realtime", false),
                            platform = platform
                        )
                    )
                }
                TransitStopResult(
                    stopId = stopId,
                    stopName = resolvedName,
                    distanceMeters = distMeters,
                    departures = list,
                    updatedAt = timeFmt.format(Date()),
                    isLoading = false,
                    error = null
                )
            }
        } catch (e: Exception) {
            TransitStopResult(
                stopName = searchStopQuery.ifBlank { "Holdeplass" },
                isLoading = false,
                error = e.localizedMessage ?: "Kunne ikke hente Entur-avganger"
            )
        }
    }

    // --- 5a. Norske Strømpriser (hvakosterstrommen.no) ---
    suspend fun fetchNorwegianPowerPrices(region: PowerPriceRegion): PowerPriceSnapshot = withContext(Dispatchers.IO) {
        try {
            val cal = Calendar.getInstance()
            val y = cal.get(Calendar.YEAR)
            val m = String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1)
            val d = String.format(Locale.US, "%02d", cal.get(Calendar.DAY_OF_MONTH))
            val curHour = cal.get(Calendar.HOUR_OF_DAY)
            val url = "https://www.hvakosterstrommen.no/api/v1/prices/$y/$m-${d}_${region.code}.json"

            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Strøm-API HTTP ${resp.code}")
                val arr = JSONArray(resp.body?.string().orEmpty())
                val mvaFactor = if (region == PowerPriceRegion.NO4) 1.0 else 1.25
                val oreList = (0 until arr.length()).map { i ->
                    val nok = arr.getJSONObject(i).optDouble("NOK_per_kWh", 0.0)
                    nok * 100.0 * mvaFactor
                }
                val curOre = oreList.getOrNull(curHour)
                val nextOre = oreList.getOrNull((curHour + 1).coerceAtMost(oreList.lastIndex))
                PowerPriceSnapshot(
                    region = region,
                    currentOreKwh = curOre,
                    nextHourOreKwh = nextOre,
                    minTodayOre = oreList.minOrNull(),
                    maxTodayOre = oreList.maxOrNull(),
                    updatedAt = timeFmt.format(Date()),
                    isLoading = false,
                    error = null
                )
            }
        } catch (e: Exception) {
            PowerPriceSnapshot(
                region = region,
                isLoading = false,
                error = e.localizedMessage ?: "Kunne ikke hente strømpris"
            )
        }
    }

    // --- 5b. Aksjer & Valuta (Yahoo Finance Chart JSON) ---
    suspend fun fetchStockQuotes(symbols: List<String>): Result<List<StockQuoteItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val out = mutableListOf<StockQuoteItem>()
            for (sym in symbols.take(8)) {
                val enc = URLEncoder.encode(sym.trim(), "UTF-8")
                val req = Request.Builder()
                    .url("https://query1.finance.yahoo.com/v8/finance/chart/$enc?interval=1d&range=1d")
                    .header("User-Agent", "Mozilla/5.0 LensLinkAndroid")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val meta = root.optJSONObject("chart")
                        ?.optJSONArray("result")
                        ?.optJSONObject(0)
                        ?.optJSONObject("meta") ?: return@use
                    val price = meta.optDouble("regularMarketPrice", 0.0)
                    val prevClose = meta.optDouble("chartPreviousClose", price)
                    val pct = if (prevClose > 0.0) ((price - prevClose) / prevClose) * 100.0 else 0.0
                    val currency = meta.optString("currency", "")
                    val shortName = meta.optString("shortName", sym).ifBlank { sym }
                    out.add(
                        StockQuoteItem(
                            symbol = sym,
                            shortName = shortName.take(18),
                            priceFormatted = String.format(Locale.US, "%.2f", price),
                            changePercent = pct,
                            currency = currency
                        )
                    )
                }
            }
            if (out.isEmpty()) throw IllegalStateException("Ingen aksjekurser mottatt")
            out
        }
    }

    // --- 4. Live RSS Nyhetsleser ---
    suspend fun fetchRssArticles(feedUrl: String): Result<List<RssArticleItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(feedUrl.trim())
                .header("User-Agent", "LensLinkAndroid/1.0")
                .build()
            val xml = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("RSS HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            parseRssXml(xml)
        }
    }

    private fun parseRssXml(xml: String): List<RssArticleItem> {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        val items = mutableListOf<RssArticleItem>()
        var inItem = false
        var tag = ""
        var title = ""
        var desc = ""
        var pub = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && items.size < 18) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        desc = ""
                        pub = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val txt = parser.text.orEmpty().trim()
                        when (tag) {
                            "title" -> title += txt
                            "description", "summary", "content" -> desc += txt
                            "pubdate", "updated" -> pub += txt
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.lowercase()
                    if (endTag == "item" || endTag == "entry") {
                        inItem = false
                        val cleanTitle = stripHtml(title)
                        val cleanDesc = stripHtml(desc)
                        if (cleanTitle.isNotBlank()) {
                            items.add(
                                RssArticleItem(
                                    title = cleanTitle,
                                    summary = cleanDesc.take(400),
                                    pubDate = pub.take(22)
                                )
                            )
                        }
                    }
                    tag = ""
                }
            }
            event = parser.next()
        }
        return items
    }

    private fun stripHtml(raw: String): String {
        return raw.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun parseIso8601Ms(iso: String): Long {
        if (iso.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (p in patterns) {
            val res = runCatching {
                SimpleDateFormat(p, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(iso)?.time
            }.getOrNull()
            if (res != null) return res
        }
        return 0L
    }
}
