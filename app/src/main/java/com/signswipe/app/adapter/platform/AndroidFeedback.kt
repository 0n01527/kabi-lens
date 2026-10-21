package com.signswipe.app.adapter.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.signswipe.core.port.Feedback
import com.signswipe.core.port.SoundCue
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/**
 * 10 ms haptic tick and the prototype's two blips (FR-29):
 * "can read" = sine 660→990 Hz in 120 ms, "not yet" = 330 Hz; 250 ms with a fast attack and exponential decay.
 * Sounds are synthesised once and played off the main thread.
 */
class AndroidFeedback(context: Context) : Feedback {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    // A small pool so quick answers do not queue their blips behind each other.
    private val executor = Executors.newFixedThreadPool(2)
    private val known by lazy { tone(660.0, 990.0) }
    private val unknown by lazy { tone(330.0, 330.0) }

    override fun haptic() {
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    override fun sound(cue: SoundCue) {
        executor.execute {
            runCatching {
                val pcm = if (cue == SoundCue.KNOWN) known else unknown
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep(300)
                } finally {
                    track.release()
                }
            }
        }
    }

    private fun tone(from: Double, to: Double): ShortArray {
        val n = (RATE * 0.25).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val f = if (t < 0.12) from * exp(ln(to / from) * t / 0.12) else to
            phase += 2 * PI * f / RATE
            val env = if (t < 0.02) 0.12 * t / 0.02 else 0.12 * exp(-(t - 0.02) * 20)
            out[i] = (sin(phase) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private companion object {
        const val RATE = 44_100
    }
}
