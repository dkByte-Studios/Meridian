package com.meridian.tracker.tracking

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.ui.Format
import java.util.Locale
import kotlin.math.roundToInt

/** When Meridian may speak during a recording. */
enum class VoiceMode(val label: String) { OFF("Off"), HEADPHONES("Headphones"), ALWAYS("Always") }

/** Speaks with the phone's own voice, so it works offline. Music gets quieter while it talks. */
class Voice(private val context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()

    private var tts: TextToSpeech? = null
    private var ready = false
    /** Said as soon as the voice has started up. */
    private var waiting = emptyList<String>()
    private var count = 0
    @Volatile private var lastId = ""

    /** Starts the phone's voice, which can take a few seconds, before there is anything to say. */
    fun prepare() {
        if (tts == null) tts = TextToSpeech(context.applicationContext) { status -> onReady(status == TextToSpeech.SUCCESS) }
    }

    /** @param first true to cut short whatever is being said, for a step change that can't wait. */
    fun say(lines: List<String>, first: Boolean) {
        if (lines.isEmpty()) return
        prepare()
        val engine = tts
        if (engine == null || !ready) {
            waiting = if (first) lines else waiting + lines
            return
        }
        // Refused during a phone call: stay quiet.
        if (audio?.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        lastId = "${++count}"
        val queue = if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (engine.speak(lines.joinToString(" "), queue, null, lastId) != TextToSpeech.SUCCESS) audio.abandonAudioFocusRequest(focus)
    }

    private fun onReady(ok: Boolean) {
        val engine = tts ?: return
        // No voice installed: the buzzes and the screen still tell you everything.
        if (!ok) { waiting = emptyList(); return }
        engine.setLanguage(Locale.US)
        engine.setAudioAttributes(attributes)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = ended(id)
            override fun onStop(id: String?, interrupted: Boolean) = ended(id)
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = ended(id)
        })
        ready = true
        val lines = waiting
        waiting = emptyList()
        say(lines, first = true)
    }

    private fun ended(id: String?) {
        if (id == lastId) audio?.abandonAudioFocusRequest(focus)
    }

    fun hush() {
        waiting = emptyList()
        if (tts?.isSpeaking == true) tts?.stop()
    }

    fun close() {
        tts?.shutdown()
        tts = null
        ready = false
        audio?.abandonAudioFocusRequest(focus)
    }

    companion object {
        private val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 23 /* TYPE_HEARING_AID, Android 9 */, 26 /* TYPE_BLE_HEADSET, Android 12 */,
        )

        /** Whether the setting, and what is plugged in, let Meridian speak right now. */
        fun allowed(context: Context): Boolean = when (Prefs.voice.value) {
            VoiceMode.OFF -> false
            VoiceMode.ALWAYS -> true
            VoiceMode.HEADPHONES -> (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
                ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.any { it.type in HEADPHONES } == true
        }
    }
}

/** Notices each full kilometre or mile, with the pace of that stretch. */
class SplitWatch(private val unitM: Double) {
    data class Split(val number: Int, val secPerKm: Double)

    private var number = 0
    private var fromM = 0.0
    private var fromMs = 0L

    fun update(distanceM: Double, movingMs: Long): Split? {
        val n = (distanceM / unitM).toInt()
        if (n <= number) return null
        val split = Split(n, (movingMs - fromMs) / (distanceM - fromM))
        number = n
        fromM = distanceM
        fromMs = movingMs
        return split
    }
}

/** The sentences Meridian says. */
object Spoken {
    fun step(s: WorkoutStep): String = "${s.name}, ${amount(s)}."

    private fun amount(s: WorkoutStep): String {
        if (s.meters != null) return "${Format.meters(s.meters)} meters"
        val sec = ((s.ms ?: 0L) / 1000).toInt()
        val min = plural(sec / 60, "minute")
        return if (sec < 60) plural(sec, "second") else if (sec % 60 == 0) min else "$min ${sec % 60}"
    }

    fun workoutDone(target: SessionTarget?, doneM: Double, movingMs: Long): String {
        val left = target?.takeIf { it.leftText(doneM, movingMs) != null } ?: return "Workout done."
        return if (left.distanceM != null) "Workout done. ${number(left.distanceM - doneM)} $units to go." else "Workout done. ${toGo(left, doneM, movingMs)}"
    }

    fun split(s: SplitWatch.Split, showsSpeed: Boolean, target: SessionTarget?, doneM: Double, movingMs: Long): String {
        val unit = if (s.number == 1) units.dropLast(1) else units
        val pace = if (showsSpeed) "${Format.speedKmh(1000.0 / s.secPerKm)} $units an hour." else "${Format.pace(s.secPerKm)} pace."
        return "${s.number} $unit. $pace ${toGo(target, doneM, movingMs)}".trim()
    }

    private fun toGo(t: SessionTarget?, doneM: Double, movingMs: Long): String = when {
        t?.leftText(doneM, movingMs) == null -> ""
        t.distanceM != null -> "${number(t.distanceM - doneM)} to go."
        else -> "${plural((t.minutes!! - movingMs / 60_000.0).roundToInt(), "minute")} to go."
    }

    private val units get() = if (Format.imperial) "miles" else "kilometers"
    private fun number(m: Double) = Format.dist1(m).removeSuffix(".0")
    private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
}
