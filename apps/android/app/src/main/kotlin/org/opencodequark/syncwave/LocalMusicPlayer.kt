package org.opencodequark.syncwave

import android.app.Activity
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import io.flutter.plugin.common.MethodChannel

/**
 * Scoped document picker / HTTPS music playback.
 * Playback stays active while navigating to a broadcast room in this Activity.
 * Not a system-wide MediaSession: Android may stop playback if the app is killed.
 */
class LocalMusicPlayer(private val activity: Activity) {
    private var mediaPlayer: MediaPlayer? = null
    private var title: String? = null
    private var preparing = false
    private var pendingLoad: MethodChannel.Result? = null

    fun status(): Map<String, Any?> {
        val p = mediaPlayer
        val playing = runCatching { p?.isPlaying ?: false }.getOrDefault(false)
        val position = if (preparing) 0 else runCatching { p?.currentPosition ?: 0 }.getOrDefault(0)
        val duration = if (preparing) 0 else runCatching { p?.duration ?: 0 }.getOrDefault(0)
        return mapOf(
            "title" to (title ?: ""),
            "hasTrack" to (p != null),
            "isPlaying" to playing,
            "loading" to preparing,
            "positionMs" to position,
            "durationMs" to duration,
        )
    }

    fun loadFile(uri: Uri, result: MethodChannel.Result) {
        val filename = uri.lastPathSegment?.substringAfterLast('/') ?: "Local audio"
        load(filename, result) { player -> player.setDataSource(activity, uri) }
    }

    fun loadUrl(rawUrl: String, result: MethodChannel.Result) {
        val url = Uri.parse(rawUrl.trim())
        if (url.scheme?.lowercase() != "https" || url.host.isNullOrBlank()) {
            result.error("invalid_music_url", "Enter a direct HTTPS audio URL.", null)
            return
        }
        load(url.host ?: "Internet audio", result) { player ->
            player.setDataSource(url.toString())
        }
    }

    private fun load(name: String, result: MethodChannel.Result, source: (MediaPlayer) -> Unit) {
        releaseCurrent()
        title = name
        val p = MediaPlayer()
        mediaPlayer = p
        preparing = true
        pendingLoad = result
        try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                attributes.setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_ALL)
            }
            p.setAudioAttributes(attributes.build())
            source(p)
            p.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) return@setOnPreparedListener
                preparing = false
                try {
                    prepared.start()
                    pendingLoad?.success(status())
                } catch (error: Exception) {
                    pendingLoad?.error("music_start_failed", error.message, null)
                } finally {
                    pendingLoad = null
                }
            }
            p.setOnErrorListener { broken, what, extra ->
                if (mediaPlayer === broken) {
                    pendingLoad?.error("music_playback_failed", "Audio error: $what ($extra)", null)
                    pendingLoad = null
                    releaseCurrent()
                }
                true
            }
            p.prepareAsync()
        } catch (error: Exception) {
            pendingLoad?.error("music_load_failed", error.message, null)
            pendingLoad = null
            releaseCurrent()
        }
    }

    fun togglePlayback(result: MethodChannel.Result) {
        val p = mediaPlayer
        if (p == null || preparing) {
            result.error("music_not_ready", "Choose an audio source first.", null)
            return
        }
        try {
            if (p.isPlaying) p.pause() else p.start()
            result.success(status())
        } catch (error: Exception) {
            result.error("music_toggle_failed", error.message, null)
        }
    }

    fun seekTo(positionMs: Int, result: MethodChannel.Result) {
        val p = mediaPlayer
        if (p == null || preparing) {
            result.error("music_not_ready", "Choose an audio source first.", null)
            return
        }
        try {
            p.seekTo(positionMs.coerceIn(0, p.duration.coerceAtLeast(0)))
            result.success(status())
        } catch (error: Exception) {
            result.error("music_seek_failed", error.message, null)
        }
    }

    fun stop(result: MethodChannel.Result) {
        releaseCurrent()
        result.success(status())
    }

    fun release() {
        releaseCurrent()
    }

    private fun releaseCurrent() {
        pendingLoad?.error("music_cancelled", "Audio source changed.", null)
        pendingLoad = null
        preparing = false
        mediaPlayer?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        mediaPlayer = null
        title = null
    }
}
