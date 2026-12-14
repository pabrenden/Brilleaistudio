package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.example.data.FitnessSessionState
import com.example.data.MetronomeState
import com.example.data.NoiseMonitorSnapshot
import com.example.data.TunerSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

class AudioAndFitnessEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val _tuner = MutableStateFlow(TunerSnapshot())
    val tuner: StateFlow<TunerSnapshot> = _tuner.asStateFlow()

    private val _metronome = MutableStateFlow(MetronomeState())
    val metronome: StateFlow<MetronomeState> = _metronome.asStateFlow()

    private val _noise = MutableStateFlow(NoiseMonitorSnapshot())
    val noise: StateFlow<NoiseMonitorSnapshot> = _noise.asStateFlow()

    private val _fitness = MutableStateFlow(FitnessSessionState())
    val fitness: StateFlow<FitnessSessionState> = _fitness.asStateFlow()

    private var audioJob: Job? = null
    private var metronomeJob: Job? = null
    private var fitnessJob: Job? = null

    private var baselineSteps: Float? = null
    private var stepListener: SensorEventListener? = null
    private var toneGen: ToneGenerator? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasActivityPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    // --- 10a. Guitar & Instrument Tuner (AudioRecord Autocorrelation) ---
    @SuppressLint("MissingPermission")
    fun toggleTuner(onUpdateHud: (TunerSnapshot) -> Unit) {
        if (_tuner.value.listening) {
            stopAudioCapture()
            onUpdateHud(_tuner.value)
            return
        }
        if (!hasMicPermission()) return
        stopAudioCapture()
        _tuner.value = _tuner.value.copy(listening = true)
        audioJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 44100
            val bufSize = maxOf(
                AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
                4096
            )
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
            }.getOrNull() ?: run {
                _tuner.value = _tuner.value.copy(listening = false)
                return@launch
            }

            val samples = ShortArray(2048)
            try {
                recorder.startRecording()
                while (isActive && _tuner.value.listening) {
                    val read = recorder.read(samples, 0, samples.size)
                    if (read > 512) {
                        val (freq, conf) = detectPitchAutocorr(samples, read, sampleRate)
                        if (freq in 55f..1100f && conf > 0.35f) {
                            val (note, cents) = frequencyToNoteAndCents(freq)
                            val snap = TunerSnapshot(
                                listening = true,
                                frequencyHz = freq,
                                noteName = note,
                                centsOffset = cents,
                                confidence = conf
                            )
                            _tuner.value = snap
                            onUpdateHud(snap)
                        }
                    }
                    delay(90L)
                }
            } finally {
                runCatching { recorder.stop(); recorder.release() }
            }
        }
    }

    // --- 10b. Visual Metronome ---
    fun setMetronomeBpm(bpm: Int) {
        _metronome.value = _metronome.value.copy(bpm = bpm.coerceIn(40, 220))
    }

    fun setMetronomeBeatsPerBar(beats: Int) {
        _metronome.value = _metronome.value.copy(beatsPerBar = beats.coerceIn(2, 6))
    }

    fun toggleMetronome(playClickSound: Boolean, onBeat: (MetronomeState) -> Unit) {
        if (_metronome.value.running) {
            metronomeJob?.cancel()
            _metronome.value = _metronome.value.copy(running = false, currentBeat = 0)
            onBeat(_metronome.value)
            return
        }
        if (playClickSound && toneGen == null) {
            toneGen = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }.getOrNull()
        }
        _metronome.value = _metronome.value.copy(running = true, currentBeat = 1)
        metronomeJob = scope.launch {
            var beat = 0
            while (isActive && _metronome.value.running) {
                val st = _metronome.value
                beat = (beat % st.beatsPerBar) + 1
                val updated = st.copy(currentBeat = beat)
                _metronome.value = updated
                if (playClickSound) {
                    val tone = if (beat == 1) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
                    runCatching { toneGen?.startTone(tone, 45) }
                }
                onBeat(updated)
                val intervalMs = (60_000L / st.bpm.coerceIn(40, 220)).coerceAtLeast(220L)
                delay(intervalMs)
            }
        }
    }

    // --- 11. Noise / Baby Monitor (dB SPL) ---
    fun setNoiseThreshold(db: Int) {
        _noise.value = _noise.value.copy(thresholdDb = db.coerceIn(45, 95))
    }

    @SuppressLint("MissingPermission")
    fun toggleNoiseMonitor(onSample: (NoiseMonitorSnapshot, Boolean) -> Unit) {
        if (_noise.value.active) {
            stopAudioCapture()
            onSample(_noise.value, false)
            return
        }
        if (!hasMicPermission()) return
        stopAudioCapture()
        _noise.value = _noise.value.copy(active = true, peakDb = 0, alertTriggered = false)
        audioJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val bufSize = maxOf(
                AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
                2048
            )
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
            }.getOrNull() ?: run {
                _noise.value = _noise.value.copy(active = false)
                return@launch
            }

            val samples = ShortArray(1024)
            var lastAlertMs = 0L
            try {
                recorder.startRecording()
                while (isActive && _noise.value.active) {
                    val read = recorder.read(samples, 0, samples.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val v = samples[i].toDouble()
                            sumSq += v * v
                        }
                        val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                        // Calibrate 16-bit PCM RMS (~1..32767) into approximate 30..105 dB SPL
                        val db = (20.0 * log10(rms) + 12.0).roundToInt().coerceIn(28, 110)
                        val cur = _noise.value
                        val exceeded = db >= cur.thresholdDb
                        val now = System.currentTimeMillis()
                        val shouldNotify = exceeded && (now - lastAlertMs > 5000L)
                        if (shouldNotify) {
                            lastAlertMs = now
                            vibrateShort()
                        }
                        val timeStr = if (shouldNotify) {
                            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
                        } else cur.lastAlertTime
                        val snap = cur.copy(
                            active = true,
                            currentDb = db,
                            peakDb = maxOf(cur.peakDb, db),
                            alertTriggered = exceeded,
                            lastAlertTime = timeStr
                        )
                        _noise.value = snap
                        onSample(snap, shouldNotify)
                    }
                    delay(220L)
                }
            } finally {
                runCatching { recorder.stop(); recorder.release() }
            }
        }
    }

    fun stopAudioCapture() {
        audioJob?.cancel()
        audioJob = null
        if (_tuner.value.listening) {
            _tuner.value = _tuner.value.copy(listening = false)
        }
        if (_noise.value.active) {
            _noise.value = _noise.value.copy(active = false)
        }
    }

    // --- 9. Fitness HUD (Step Sensor + Timer + Pace) ---
    fun toggleFitnessSession(
        getGpsDistanceAndSpeed: () -> Pair<Float, Float>,
        onTick: (FitnessSessionState) -> Unit
    ) {
        if (_fitness.value.active) {
            pauseFitnessSession()
            onTick(_fitness.value)
            return
        }
        startStepSensor()
        _fitness.value = _fitness.value.copy(active = true)
        fitnessJob?.cancel()
        fitnessJob = scope.launch {
            while (isActive && _fitness.value.active) {
                delay(1000L)
                val (gpsDist, gpsSpeed) = getGpsDistanceAndSpeed()
                val cur = _fitness.value
                val secs = cur.elapsedSeconds + 1L
                val estDistFromSteps = cur.steps * 0.76f
                val dist = maxOf(gpsDist, estDistFromSteps)
                val pace = if (dist >= 40f) {
                    val secPerKm = (secs / (dist / 1000f)).roundToInt().coerceIn(120, 1800)
                    String.format(Locale.US, "%d:%02d", secPerKm / 60, secPerKm % 60)
                } else {
                    "--:--"
                }
                val updated = cur.copy(
                    elapsedSeconds = secs,
                    distanceMeters = dist,
                    speedKmh = gpsSpeed,
                    paceMinPerKm = pace
                )
                _fitness.value = updated
                if (secs % 2L == 0L) onTick(updated)
            }
        }
    }

    fun pauseFitnessSession() {
        fitnessJob?.cancel()
        stopStepSensor()
        _fitness.value = _fitness.value.copy(active = false)
    }

    fun recordFitnessLap(onUpdate: (FitnessSessionState) -> Unit) {
        val cur = _fitness.value
        val km = String.format(Locale.US, "%.2f km", cur.distanceMeters / 1000f)
        val t = String.format(Locale.US, "%02d:%02d", cur.elapsedSeconds / 60, cur.elapsedSeconds % 60)
        val lapStr = "Runde ${cur.laps.size + 1}: $t • $km (${cur.paceMinPerKm}/km)"
        val updated = cur.copy(laps = (listOf(lapStr) + cur.laps).take(10))
        _fitness.value = updated
        onUpdate(updated)
    }

    fun resetFitnessSession(onReset: (FitnessSessionState) -> Unit) {
        pauseFitnessSession()
        baselineSteps = null
        _fitness.value = FitnessSessionState()
        onReset(_fitness.value)
    }

    private fun startStepSensor() {
        val sm = sensorManager ?: return
        stopStepSensor()
        val counter = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val detector = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val chosen = counter ?: detector ?: return
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                    val total = event.values.firstOrNull() ?: return
                    if (baselineSteps == null) baselineSteps = total
                    val delta = (total - (baselineSteps ?: total)).roundToInt().coerceAtLeast(0)
                    _fitness.value = _fitness.value.copy(steps = delta)
                } else if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                    _fitness.value = _fitness.value.copy(steps = _fitness.value.steps + 1)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        stepListener = listener
        sm.registerListener(listener, chosen, SensorManager.SENSOR_DELAY_UI)
    }

    private fun stopStepSensor() {
        stepListener?.let { runCatching { sensorManager?.unregisterListener(it) } }
        stepListener = null
    }

    private fun detectPitchAutocorr(samples: ShortArray, len: Int, sampleRate: Int): Pair<Float, Float> {
        var energy = 0.0
        for (i in 0 until len) {
            val s = samples[i].toDouble()
            energy += s * s
        }
        val rms = sqrt(energy / len)
        if (rms < 180.0) return 0f to 0f

        val minLag = sampleRate / 1000
        val maxLag = minOf(len / 2, sampleRate / 60)
        var bestLag = -1
        var bestCorr = 0.0
        for (lag in minLag..maxLag) {
            var num = 0.0
            var d1 = 0.0
            var d2 = 0.0
            for (i in 0 until len - lag) {
                val a = samples[i].toDouble()
                val b = samples[i + lag].toDouble()
                num += a * b
                d1 += a * a
                d2 += b * b
            }
            val denom = sqrt(d1 * d2).coerceAtLeast(1.0)
            val corr = num / denom
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        if (bestLag <= 0) return 0f to 0f
        return (sampleRate.toFloat() / bestLag.toFloat()) to bestCorr.toFloat()
    }

    private fun frequencyToNoteAndCents(freq: Float): Pair<String, Int> {
        val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val midiFloat = 69.0 + 12.0 * (ln(freq / 440.0) / ln(2.0))
        val midiNearest = midiFloat.roundToInt()
        val cents = ((midiFloat - midiNearest) * 100.0).roundToInt().coerceIn(-50, 50)
        val noteName = noteNames[((midiNearest % 12) + 12) % 12]
        val octave = (midiNearest / 12) - 1
        return "$noteName$octave" to cents
    }

    @SuppressLint("MissingPermission")
    private fun vibrateShort() {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(180)
            }
        }
    }

    fun release() {
        stopAudioCapture()
        metronomeJob?.cancel()
        pauseFitnessSession()
        runCatching { toneGen?.release() }
        toneGen = null
    }
}
