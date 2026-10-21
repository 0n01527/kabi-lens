package com.signswipe.app.adapter.audio

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.ClipPlayer
import com.signswipe.core.port.PlayResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Plays bundled mp3 clips with MediaPlayer at the chosen speed (pitch kept). One player at a time; always released. */
class MediaPlayerClipPlayer(private val assets: AssetManager, private val catalog: AssetVoiceCatalog) : ClipPlayer {
    private var current: Playing? = null

    private class Playing(val player: MediaPlayer, val done: (PlayResult) -> Unit)

    override suspend fun play(voice: Voice, text: String, rate: Float): PlayResult = withContext(Dispatchers.Main.immediate) {
        stop()
        val path = catalog.path(voice, text) ?: return@withContext PlayResult.FAILED
        suspendCancellableCoroutine { cont ->
            val player = MediaPlayer()
            var finished = false
            fun finish(r: PlayResult) {
                if (finished) return
                finished = true
                if (current?.player === player) current = null
                runCatching { player.release() }
                if (cont.isActive) cont.resume(r)
            }
            current = Playing(player) { finish(it) }
            cont.invokeOnCancellation { finish(PlayResult.STOPPED) }
            try {
                assets.openFd(path).use { fd -> player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
                player.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                player.setOnCompletionListener { finish(PlayResult.COMPLETED) }
                player.setOnErrorListener { _, _, _ -> finish(PlayResult.FAILED); true }
                player.setOnPreparedListener { p ->
                    runCatching { p.playbackParams = p.playbackParams.setSpeed(rate).setPitch(1f) }
                    if (!finished) p.start()
                }
                player.prepareAsync()
            } catch (e: Exception) {
                finish(PlayResult.FAILED)
            }
        }
    }

    override fun stop() {
        current?.done?.invoke(PlayResult.STOPPED)
        current = null
    }
}
