package com.example.hardware

import com.example.data.DatexConfig
import com.example.data.RoadAlertItem
import com.example.data.RoadAlertType
import com.example.data.RoadRadarState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real Norwegian road alerts & radar engine:
 * - Statens vegvesen NVDB API v4: Type 162 (Fotoboks / ATK), Type 775 (Streknings-ATK), Type 105 (Fartsgrense)
 * - Open-Meteo: Road frost / freezing rain / snow alert
 * - Statens vegvesen DATEX II v3.1 (optional free Basic Auth): Roadworks, queues, closed mountain passes
 */
object RoadAlertsEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    suspend fun fetchRoadAlertsAround(
        lat: Double,
        lon: Double,
        datexConfig: DatexConfig,
        wasActive: Boolean
    ): RoadRadarState = withContext(Dispatchers.IO) {
        val alerts = mutableListOf<RoadAlertItem>()
        var speedLimit: Int? = null
        var roadTemp: Double? = null
        var slippery = false
        var datexOk = false
        val errors = mutableListOf<String>()

        // ~35 km bounding box around current position
        val dLat = 0.32
        val dLon = 0.60
        val bbox = String.format(
            Locale.US,
            "%.5f,%.5f,%.5f,%.5f",
            lon - dLon,
            lat - dLat,
            lon + dLon,
            lat + dLat
        )

        // 1. NVDB Type 162: Fotoboks (ATK-punkt)
        runCatching {
            val query = "kartutsnitt=$bbox&srid=4326&inkluder=egenskaper,geometri,lokasjon&antall=60"
            val body = fetchNvdbVegobjekterJson(162, query)
            val root = JSONObject(body)
            val objs = root.optJSONArray("objekter")
            if (objs != null) {
                for (i in 0 until objs.length()) {
                    val obj = objs.getJSONObject(i)
                    val id = obj.optLong("id", i.toLong()).toString()
                    val wkt = extractNvdbWkt(obj)
                    val coord = parseFirstWktPoint(wkt) ?: continue
                    val dist = haversineMeters(lat, lon, coord.first, coord.second)
                    val roadName = extractNvdbRoadRef(obj)
                    val props = extractNvdbPropsMap(obj)
                    val limit = props["Fartsgrense"]?.filter { it.isDigit() }?.toIntOrNull()
                    val place = props["Stedsnavn"] ?: props["Navn"] ?: roadName.ifBlank { "Fotoboks" }
                    alerts.add(
                        RoadAlertItem(
                            id = "atk_$id",
                            type = RoadAlertType.SPEED_CAMERA,
                            title = "Fotoboks: $place",
                            roadName = roadName,
                            speedLimitKmh = limit,
                            distanceMeters = dist,
                            lat = coord.first,
                            lon = coord.second,
                            detail = limit?.let { "Fartsgrense $it km/t" } ?: "Automatisk trafikkontroll"
                        )
                    )
                }
            }
        }.onFailure { errors.add("NVDB Fotoboks: ${it.localizedMessage}") }

        // 2. NVDB Type 775: Streknings-ATK
        runCatching {
            val query = "kartutsnitt=$bbox&srid=4326&inkluder=egenskaper,geometri,lokasjon&antall=25"
            val body = fetchNvdbVegobjekterJson(775, query)
            val root = JSONObject(body)
            val objs = root.optJSONArray("objekter") ?: return@runCatching
            for (i in 0 until objs.length()) {
                val obj = objs.getJSONObject(i)
                val id = obj.optLong("id", i.toLong()).toString()
                val wkt = extractNvdbWkt(obj)
                val coord = parseFirstWktPoint(wkt) ?: continue
                val dist = haversineMeters(lat, lon, coord.first, coord.second)
                val roadName = extractNvdbRoadRef(obj)
                alerts.add(
                    RoadAlertItem(
                        id = "satk_$id",
                        type = RoadAlertType.SECTION_CONTROL,
                        title = "Streknings-ATK ${roadName.ifBlank { "" }}".trim(),
                        roadName = roadName,
                        distanceMeters = dist,
                        lat = coord.first,
                        lon = coord.second,
                        detail = "Gjennomsnittsmåling av fart"
                    )
                )
            }
        }

        // 3. NVDB Type 105: Gjeldende Fartsgrense nærmest GPS (liten boks ~600m)
        runCatching {
            val smallBox = String.format(
                Locale.US,
                "%.5f,%.5f,%.5f,%.5f",
                lon - 0.006,
                lat - 0.004,
                lon + 0.006,
                lat + 0.004
            )
            val query = "kartutsnitt=$smallBox&srid=4326&inkluder=egenskaper,geometri&antall=10"
            val body = fetchNvdbVegobjekterJson(105, query)
            val root = JSONObject(body)
            val objs = root.optJSONArray("objekter") ?: return@runCatching
            var bestDist = Int.MAX_VALUE
            for (i in 0 until objs.length()) {
                val obj = objs.getJSONObject(i)
                val props = extractNvdbPropsMap(obj)
                val lim = props["Fartsgrense"]?.filter { it.isDigit() }?.toIntOrNull() ?: continue
                val coord = parseFirstWktPoint(extractNvdbWkt(obj))
                val dist = if (coord != null) haversineMeters(lat, lon, coord.first, coord.second) else 100
                if (dist < bestDist) {
                    bestDist = dist
                    speedLimit = lim
                }
            }
        }

        // 4. Glatt føre / Frostvarsel (Open-Meteo live temp + nedbør)
        runCatching {
            val wUrl = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,precipitation,snowfall,weather_code",
                lat,
                lon
            )
            val req = Request.Builder().url(wUrl).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val cur = JSONObject(resp.body?.string().orEmpty()).optJSONObject("current") ?: return@use
                val t = cur.optDouble("temperature_2m", 99.0)
                val snow = cur.optDouble("snowfall", 0.0)
                val precip = cur.optDouble("precipitation", 0.0)
                val code = cur.optInt("weather_code", 0)
                if (t < 90.0) roadTemp = t
                val freezingCode = code in listOf(56, 57, 66, 67, 71, 73, 75, 77, 85, 86)
                slippery = t <= 2.0 && (precip > 0.0 || snow > 0.0 || freezingCode || t <= 0.5)
                if (slippery) {
                    alerts.add(
                        RoadAlertItem(
                            id = "frost_now",
                            type = RoadAlertType.SLIPPERY_ROAD,
                            title = "Fare for glatt føre (${String.format(Locale.US, "%.1f", t)}°C)",
                            roadName = "Posisjonen din",
                            distanceMeters = 0,
                            lat = lat,
                            lon = lon,
                            detail = if (snow > 0 || freezingCode) "Snø/underkjølt regn observert" else "Temperatur nær frysepunktet"
                        )
                    )
                }
            }
        }

        // 5. Statens vegvesen DATEX II v3.1 (Vegarbeid, Kø, Stengt Fjellovergang) hvis pålogging er lagt inn
        if (datexConfig.username.isNotBlank() && datexConfig.password.isNotBlank()) {
            runCatching {
                val req = Request.Builder()
                    .url("https://datex-server-get-v3-1.atlas.vegvesen.no/datexapi/GetSituation/pullsnapshotdata")
                    .header("Authorization", Credentials.basic(datexConfig.username, datexConfig.password))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("DATEX HTTP ${resp.code}")
                    val xml = resp.body?.string().orEmpty()
                    val parsed = parseDatexSituationsXml(xml, lat, lon)
                    alerts.addAll(parsed)
                    datexOk = true
                }
            }.onFailure { errors.add("DATEX II: ${it.localizedMessage}") }
        }

        val sorted = alerts.sortedBy { it.distanceMeters }.take(40)
        val nearestWarn = sorted.firstOrNull {
            it.distanceMeters <= 1200 || it.type == RoadAlertType.SLIPPERY_ROAD || it.isClosed
        }

        RoadRadarState(
            active = wasActive,
            isLoading = false,
            currentSpeedLimitKmh = speedLimit,
            roadTempC = roadTemp,
            isSlipperyRisk = slippery,
            alerts = sorted,
            activeWarning = nearestWarn,
            datexConnected = datexOk,
            lastUpdated = timeFmt.format(Date()),
            statusMessage = buildString {
                append("${sorted.size} veghendelser/ATK funnet")
                if (!datexOk && datexConfig.username.isBlank()) append(" • Legg inn gratis DATEX for vegarbeid/fjell")
            },
            error = errors.firstOrNull()
        )
    }

    private fun parseDatexSituationsXml(xml: String, userLat: Double, userLon: Double): List<RoadAlertItem> {
        val out = mutableListOf<RoadAlertItem>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val p = factory.newPullParser()
        p.setInput(StringReader(xml))

        var inRecord = false
        var recId = ""
        var recordTypeAttr = ""
        var comment = ""
        var roadName = ""
        var recLat: Double? = null
        var recLon: Double? = null
        var isClosed = false
        var currentTag = ""

        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT && out.size < 60) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    currentTag = p.name.orEmpty()
                    if (currentTag == "situationRecord") {
                        inRecord = true
                        recId = p.getAttributeValue(null, "id") ?: "dx_${out.size}"
                        recordTypeAttr = (0 until p.attributeCount)
                            .firstOrNull { p.getAttributeName(it).endsWith("type") }
                            ?.let { p.getAttributeValue(it) }
                            .orEmpty()
                        comment = ""
                        roadName = ""
                        recLat = null
                        recLon = null
                        isClosed = false
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inRecord) {
                        val txt = p.text.orEmpty().trim()
                        if (txt.isNotEmpty()) {
                            when (currentTag) {
                                "value" -> if (comment.length < 140) comment = "$comment $txt".trim()
                                "roadNumber", "roadName" -> if (roadName.isBlank()) roadName = txt
                                "latitude" -> if (recLat == null) recLat = txt.toDoubleOrNull()
                                "longitude" -> if (recLon == null) recLon = txt.toDoubleOrNull()
                                "roadOrCarriagewayOrLaneManagementType" -> {
                                    if ("closed" in txt.lowercase()) isClosed = true
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (p.name == "situationRecord" && inRecord) {
                        inRecord = false
                        val lat = recLat
                        val lon = recLon
                        if (lat != null && lon != null) {
                            val dist = haversineMeters(userLat, userLon, lat, lon)
                            val low = "$recordTypeAttr $comment".lowercase()
                            val alertType = when {
                                isClosed || "fjell" in low || "vinterstengt" in low || "kolonne" in low -> RoadAlertType.MOUNTAIN_PASS
                                "roadworks" in low || "vegarbeid" in low || "maintenance" in low -> RoadAlertType.ROADWORK
                                "snow" in low || "ice" in low || "glatt" in low || "poor" in low -> RoadAlertType.SLIPPERY_ROAD
                                else -> RoadAlertType.QUEUE_INCIDENT
                            }
                            if (dist <= 120_000 || (alertType == RoadAlertType.MOUNTAIN_PASS && isClosed)) {
                                val titlePrefix = when {
                                    isClosed -> "STENGT"
                                    alertType == RoadAlertType.ROADWORK -> "Vegarbeid"
                                    alertType == RoadAlertType.MOUNTAIN_PASS -> "Fjellovergang"
                                    else -> "Trafikkmelding"
                                }
                                out.add(
                                    RoadAlertItem(
                                        id = "dx_$recId",
                                        type = alertType,
                                        title = "$titlePrefix ${roadName.ifBlank { "" }}".trim(),
                                        roadName = roadName,
                                        distanceMeters = dist,
                                        lat = lat,
                                        lon = lon,
                                        detail = comment.ifBlank { recordTypeAttr }.take(120),
                                        isClosed = isClosed
                                    )
                                )
                            }
                        }
                    }
                    currentTag = ""
                }
            }
            ev = p.next()
        }
        return out
    }

    private fun fetchNvdbVegobjekterJson(typeId: Int, query: String): String {
        val candidates = listOf(
            "https://nvdbapiles.atlas.vegvesen.no/vegobjekter/api/v4/vegobjekter/$typeId?$query",
            "https://nvdbapiles.atlas.vegvesen.no/api/v4/vegobjekter/$typeId?$query"
        )
        var lastCode = 0
        for (url in candidates) {
            val req = Request.Builder()
                .url(url)
                .header("X-Client", "LensLinkAndroid")
                .header("User-Agent", "LensLinkAndroid/1.0")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    return resp.body?.string().orEmpty()
                }
                lastCode = resp.code
                if (resp.code != 404) {
                    throw IllegalStateException("NVDB ATK HTTP ${resp.code}")
                }
            }
        }
        throw IllegalStateException("NVDB ATK HTTP $lastCode")
    }

    private fun extractNvdbRoadRef(obj: JSONObject): String {
        val vref = obj.optJSONObject("lokasjon")?.optJSONArray("vegsystemreferanser")?.optJSONObject(0)
        return vref?.optString("kortform").orEmpty()
    }

    private fun extractNvdbPropsMap(obj: JSONObject): Map<String, String> {
        val arr = obj.optJSONArray("egenskaper") ?: return emptyMap()
        val map = HashMap<String, String>()
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            val name = e.optString("navn")
            val valStr = e.opt("verdi")?.toString().orEmpty()
            if (name.isNotBlank() && valStr.isNotBlank() && valStr != "null") {
                map[name] = valStr
            }
        }
        return map
    }

    private fun extractNvdbWkt(obj: JSONObject): String {
        val direct = obj.optJSONObject("geometri")?.optString("wkt").orEmpty()
        if (direct.isNotBlank()) return direct
        return obj.optJSONObject("lokasjon")?.optJSONObject("geometri")?.optString("wkt").orEmpty()
    }

    private fun parseFirstWktPoint(wkt: String): Pair<Double, Double>? {
        // WKT in NVDB SRID=4326 can be POINT (lon lat) or LINESTRING Z (lon lat alt, ...)
        val match = Regex("(-?\\d+(?:\\.\\d+)?)\\s+(-?\\d+(?:\\.\\d+)?)").find(wkt) ?: return null
        val first = match.groupValues[1].toDoubleOrNull() ?: return null
        val second = match.groupValues[2].toDoubleOrNull() ?: return null
        // Norway coordinates: lat ~ 57..72, lon ~ 4..32
        return if (first in 55.0..75.0 && second in 2.0..35.0) {
            first to second
        } else {
            second to first
        }
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return (2 * r * asin(sqrt(a))).toInt()
    }
}
