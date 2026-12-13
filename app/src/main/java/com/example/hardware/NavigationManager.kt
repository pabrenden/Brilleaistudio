package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.NavStep
import com.example.data.NavigationState
import com.example.data.TravelMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class NavigationManager(private val context: Context) {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(NavigationState())
    val state: StateFlow<NavigationState> = _state.asStateFlow()

    private var listeningLocation = false
    private var listeningCompass = false
    private var lastFixLat: Double? = null
    private var lastFixLon: Double? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            onNewLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private val compassListener = object : SensorEventListener {
        private val rotationMatrix = FloatArray(9)
        private val orientationAngles = FloatArray(3)

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val azimuthDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                val normalized = (azimuthDeg + 360f) % 360f
                _state.value = _state.value.copy(headingDegrees = normalized)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun startSensorsAndGps() {
        val lm = locationManager
        if (hasLocationPermission() && !listeningLocation && lm != null) {
            listeningLocation = true
            runCatching {
                val lastGps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                val lastNet = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                (lastGps ?: lastNet)?.let { onNewLocation(it) }
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        2500L,
                        4f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        4000L,
                        8f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                }
            }
        }

        val sm = sensorManager
        if (!listeningCompass && sm != null) {
            val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            if (rotSensor != null) {
                listeningCompass = true
                sm.registerListener(compassListener, rotSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    fun stopSensorsAndGps() {
        if (listeningLocation) {
            runCatching { locationManager?.removeUpdates(locationListener) }
            listeningLocation = false
        }
        if (listeningCompass) {
            runCatching { sensorManager?.unregisterListener(compassListener) }
            listeningCompass = false
        }
    }

    fun setTravelMode(mode: TravelMode) {
        _state.value = _state.value.copy(travelMode = mode)
    }

    fun stepForward(): Boolean {
        val st = _state.value
        if (st.steps.isEmpty()) return false
        val nextIdx = (st.currentStepIndex + 1).coerceAtMost(st.steps.lastIndex)
        _state.value = st.copy(currentStepIndex = nextIdx)
        return true
    }

    fun stepBackward() {
        val st = _state.value
        if (st.steps.isEmpty()) return
        val prevIdx = (st.currentStepIndex - 1).coerceAtLeast(0)
        _state.value = st.copy(currentStepIndex = prevIdx)
    }

    fun stopNavigation() {
        _state.value = _state.value.copy(isNavigating = false)
    }

    fun resetTripStats() {
        lastFixLat = null
        lastFixLon = null
        _state.value = _state.value.copy(
            maxSpeedKmh = 0f,
            tripDistanceMeters = 0f
        )
    }

    suspend fun searchAndRoute(query: String, mode: TravelMode = _state.value.travelMode): NavigationState {
        val clean = query.trim()
        if (clean.isEmpty()) return _state.value

        _state.value = _state.value.copy(
            destinationQuery = clean,
            travelMode = mode,
            isSearching = true,
            errorMessage = null
        )

        return withContext(Dispatchers.IO) {
            try {
                // 1. Geocode destination with OpenStreetMap Nominatim
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val nomReq = Request.Builder()
                    .url("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
                    .header("User-Agent", "LensLinkAndroidApp/1.0")
                    .build()

                val (destLat, destLon, destLabel) = httpClient.newCall(nomReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException("Stedsøk feilet (HTTP ${resp.code})")
                    val arr = JSONArray(raw)
                    if (arr.length() == 0) throw IllegalStateException("Fant ingen treff for «$clean»")
                    val first = arr.getJSONObject(0)
                    Triple(
                        first.getString("lat").toDouble(),
                        first.getString("lon").toDouble(),
                        first.optString("display_name", clean).substringBefore(",").ifBlank { clean }
                    )
                }

                // 2. Fetch real turn-by-turn route from OSRM
                val curLat = _state.value.currentLat
                val curLon = _state.value.currentLon
                val osrmUrl = "https://router.project-osrm.org/route/v1/${mode.osrmProfile}/" +
                    "$curLon,$curLat;$destLon,$destLat?overview=full&geometries=geojson&steps=true"

                val routeReq = Request.Builder()
                    .url(osrmUrl)
                    .header("User-Agent", "LensLinkAndroidApp/1.0")
                    .build()

                val updated = httpClient.newCall(routeReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException("Ruteberegning feilet (HTTP ${resp.code})")
                    val json = JSONObject(raw)
                    val routes = json.optJSONArray("routes")
                    if (routes == null || routes.length() == 0) {
                        throw IllegalStateException("Fant ingen rute til $destLabel")
                    }
                    val route = routes.getJSONObject(0)
                    val totalDist = route.optDouble("distance", 0.0).roundToInt()
                    val totalDur = route.optDouble("duration", 0.0).roundToInt()
                    val coords = route.optJSONObject("geometry")?.optJSONArray("coordinates")?.toString() ?: "[]"

                    val parsedSteps = mutableListOf<NavStep>()
                    val legs = route.optJSONArray("legs")
                    if (legs != null && legs.length() > 0) {
                        val stepsArr = legs.getJSONObject(0).optJSONArray("steps")
                        if (stepsArr != null) {
                            for (i in 0 until stepsArr.length()) {
                                val s = stepsArr.getJSONObject(i)
                                val maneuver = s.optJSONObject("maneuver")
                                val type = maneuver?.optString("type").orEmpty()
                                val mod = maneuver?.optString("modifier").orEmpty()
                                val locArr = maneuver?.optJSONArray("location")
                                val stepLon = locArr?.optDouble(0, curLon) ?: curLon
                                val stepLat = locArr?.optDouble(1, curLat) ?: curLat
                                val street = s.optString("name", "").ifBlank { "vei" }
                                val dist = s.optDouble("distance", 0.0).roundToInt()
                                val (arrow, instr) = formatNorwegianManeuver(type, mod, street)
                                parsedSteps.add(
                                    NavStep(
                                        instruction = instr,
                                        streetName = street,
                                        distanceMeters = dist,
                                        arrowSymbol = arrow,
                                        lat = stepLat,
                                        lon = stepLon
                                    )
                                )
                            }
                        }
                    }

                    _state.value.copy(
                        destinationName = destLabel,
                        destLat = destLat,
                        destLon = destLon,
                        steps = parsedSteps,
                        currentStepIndex = 0,
                        totalDistanceMeters = totalDist,
                        totalDurationSeconds = totalDur,
                        routeGeoJsonCoords = coords,
                        isSearching = false,
                        isNavigating = true,
                        errorMessage = null
                    )
                }

                _state.value = updated
                updated
            } catch (e: Exception) {
                val errState = _state.value.copy(
                    isSearching = false,
                    errorMessage = e.localizedMessage ?: "Kunne ikke finne rute"
                )
                _state.value = errState
                errState
            }
        }
    }

    fun formatGlassesHudStep(): Pair<String, String> {
        val st = _state.value
        if (st.steps.isEmpty()) {
            return "Kart & Veiviser" to "Søk etter mål for sving-for-sving i brillene."
        }
        val step = st.steps.getOrElse(st.currentStepIndex) { st.steps.last() }
        val totalKm = String.format("%.1f km", st.totalDistanceMeters / 1000.0)
        val totalMin = (st.totalDurationSeconds / 60).coerceAtLeast(1)
        val title = "${step.arrowSymbol} ${step.instruction}"
        val body = "${step.distanceMeters} m  •  Steg ${st.currentStepIndex + 1}/${st.steps.size}\n" +
            "Mål: ${st.destinationName} ($totalKm / ~$totalMin min)"
        return title to body
    }

    private fun onNewLocation(location: Location) {
        val st = _state.value
        var stepIdx = st.currentStepIndex
        if (st.isNavigating && st.steps.size > stepIdx + 1) {
            val nextTarget = st.steps[stepIdx + 1]
            val results = FloatArray(1)
            Location.distanceBetween(
                location.latitude,
                location.longitude,
                nextTarget.lat,
                nextTarget.lon,
                results
            )
            if (results[0] < 25f) {
                stepIdx += 1
            }
        }

        val speedKmh = if (location.hasSpeed()) (location.speed * 3.6f).coerceAtLeast(0f) else 0f
        val maxSpeed = maxOf(st.maxSpeedKmh, speedKmh)
        var addedMeters = 0f
        val prevLat = lastFixLat
        val prevLon = lastFixLon
        if (prevLat != null && prevLon != null) {
            val distRes = FloatArray(1)
            Location.distanceBetween(prevLat, prevLon, location.latitude, location.longitude, distRes)
            if (distRes[0] in 2.5f..500f) {
                addedMeters = distRes[0]
            }
        }
        lastFixLat = location.latitude
        lastFixLon = location.longitude

        _state.value = st.copy(
            currentLat = location.latitude,
            currentLon = location.longitude,
            hasGpsLock = true,
            currentStepIndex = stepIdx,
            speedKmh = speedKmh,
            maxSpeedKmh = maxSpeed,
            tripDistanceMeters = st.tripDistanceMeters + addedMeters,
            altitudeMeters = if (location.hasAltitude()) location.altitude else st.altitudeMeters
        )
    }

    private fun formatNorwegianManeuver(type: String, modifier: String, street: String): Pair<String, String> {
        return when (type) {
            "arrive" -> "⚑" to "Fremme ved målet!"
            "depart" -> "↑" to "Start langs $street"
            "roundabout", "rotary" -> "⟳" to "Ta rundkjøringen inn på $street"
            else -> when {
                "sharp right" in modifier -> "↳" to "Skarp sving til høyre inn i $street"
                "slight right" in modifier -> "↗" to "Hold svakt til høyre inn i $street"
                "right" in modifier -> "↱" to "Sving til høyre inn i $street"
                "sharp left" in modifier -> "↲" to "Skarp sving til venstre inn i $street"
                "slight left" in modifier -> "↖" to "Hold svakt til venstre inn i $street"
                "left" in modifier -> "↰" to "Sving til venstre inn i $street"
                "uturn" in modifier -> "↺" to "Snu tilbake på $street"
                else -> "↑" to "Fortsett rett fram på $street"
            }
        }
    }
}
