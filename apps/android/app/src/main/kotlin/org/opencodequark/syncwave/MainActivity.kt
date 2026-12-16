package org.opencodequark.syncwave

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.util.Log
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    companion object {
        private const val REQUEST_MEDIA_PROJECTION = 41002
        private const val REQUEST_MUSIC_PICKER = 41003
        private const val TAG = "SyncWave.MainActivity"

        var mediaProjectionResultCode: Int = Activity.RESULT_CANCELED
        var mediaProjectionData: Intent? = null

        fun clearProjectionPermission() {
            mediaProjectionResultCode = Activity.RESULT_CANCELED
            mediaProjectionData = null
        }
    }

    private val methodChannelName = "org.opencodequark.syncwave/audio_capture"
    private val packageInfoChannelName = "org.opencodequark.syncwave/package_info"
    private val eventChannelName = "org.opencodequark.syncwave/audio_capture_events"
    private val musicChannelName = "org.opencodequark.syncwave/music_player"
    private val musicPlayer by lazy { LocalMusicPlayer(this) }
    private var pendingMusicPickerResult: MethodChannel.Result? = null

    private var pendingPermissionResult: MethodChannel.Result? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, methodChannelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "isSupported" -> {
                        result.success(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    }

                    "requestCapturePermission" -> {
                        requestCapturePermission(result)
                    }

                    "startCapture" -> {
                        val useSystemAudio = call.argument<Boolean>("useSystemAudio") ?: true
                        val useMicrophone = call.argument<Boolean>("useMicrophone") ?: false
                        try {
                            Log.d(
                                TAG,
                                "startCapture requested useSystemAudio=$useSystemAudio useMicrophone=$useMicrophone",
                            )
                            startAudioCaptureService(
                                useSystemAudio = useSystemAudio,
                                useMicrophone = useMicrophone,
                            )
                            result.success(true)
                        } catch (error: Exception) {
                            Log.e(TAG, "Failed to start capture service", error)
                            result.error(
                                "start_capture_failed",
                                error.message ?: "Unable to start capture service.",
                                null,
                            )
                        }
                    }

                    "stopCapture" -> {
                        try {
                            Log.d(TAG, "stopCapture requested")
                            stopAudioCaptureService()
                            result.success(true)
                        } catch (error: Exception) {
                            Log.e(TAG, "Failed to stop capture service", error)
                            result.error(
                                "stop_capture_failed",
                                error.message ?: "Unable to stop capture service.",
                                null,
                            )
                        }
                    }

                    else -> result.notImplemented()
                }
            }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, packageInfoChannelName)
            .setMethodCallHandler { call, result ->
                if (call.method != "getInstalledVersion") {
                    result.notImplemented()
                    return@setMethodCallHandler
                }
                try {
                    @Suppress("DEPRECATION")
                    val info = packageManager.getPackageInfo(packageName, 0)
                    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        info.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        info.versionCode.toLong()
                    }
                    result.success(mapOf("versionName" to (info.versionName ?: ""), "versionCode" to versionCode.toString()))
                } catch (error: Exception) {
                    result.error("package_version_unavailable", error.message, null)
                }
            }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, musicChannelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "pickAudio" -> {
                        if (pendingMusicPickerResult != null) {
                            result.error("picker_busy", "Music picker is already open.", null)
                        } else {
                            pendingMusicPickerResult = result
                            try {
                                val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "audio/*"
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                                }
                                @Suppress("DEPRECATION")
                                startActivityForResult(picker, REQUEST_MUSIC_PICKER)
                            } catch (error: Exception) {
                                pendingMusicPickerResult = null
                                result.error("picker_failed", error.message, null)
                            }
                        }
                    }
                    "playUrl" -> musicPlayer.loadUrl(call.argument<String>("url").orEmpty(), result)
                    "togglePlayback" -> musicPlayer.togglePlayback(result)
                    "seekTo" -> musicPlayer.seekTo(call.argument<Int>("positionMs") ?: 0, result)
                    "stop" -> musicPlayer.stop(result)
                    "getStatus" -> result.success(musicPlayer.status())
                    else -> result.notImplemented()
                }
            }

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, eventChannelName)
            .setStreamHandler(
                object : EventChannel.StreamHandler {
                    override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                        AudioCaptureEventBus.attachSink(events)
                    }

                    override fun onCancel(arguments: Any?) {
                        AudioCaptureEventBus.attachSink(null)
                    }
                },
            )
    }

    private fun requestCapturePermission(result: MethodChannel.Result) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Log.w(TAG, "MediaProjection requested on unsupported Android version")
            result.success(false)
            return
        }

        if (pendingPermissionResult != null) {
            Log.w(TAG, "MediaProjection permission request already in progress")
            result.error("permission_in_progress", "Permission request already in progress.", null)
            return
        }

        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        pendingPermissionResult = result
        Log.d(TAG, "Launching MediaProjection permission dialog")
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_MEDIA_PROJECTION)
    }

    private fun startAudioCaptureService(useSystemAudio: Boolean, useMicrophone: Boolean) {
        val intent = Intent(this, AudioCaptureForegroundService::class.java).apply {
            action = AudioCaptureForegroundService.ACTION_START
            putExtra(AudioCaptureForegroundService.EXTRA_USE_SYSTEM_AUDIO, useSystemAudio)
            putExtra(AudioCaptureForegroundService.EXTRA_USE_MICROPHONE, useMicrophone)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopAudioCaptureService() {
        val intent = Intent(this, AudioCaptureForegroundService::class.java).apply {
            action = AudioCaptureForegroundService.ACTION_STOP
        }
        startService(intent)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_MUSIC_PICKER) {
            val callback = pendingMusicPickerResult
            pendingMusicPickerResult = null
            if (callback != null) {
                val uri: Uri? = if (resultCode == Activity.RESULT_OK) data?.data else null
                if (uri == null) {
                    callback.success(null)
                } else {
                    try {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: SecurityException) {
                        // Document access remains valid for the current session.
                    }
                    musicPlayer.loadFile(uri, callback)
                }
            }
            return
        }

        if (requestCode != REQUEST_MEDIA_PROJECTION) {
            return
        }

        val granted = resultCode == Activity.RESULT_OK && data != null
        if (granted) {
            mediaProjectionResultCode = resultCode
            mediaProjectionData = data
            Log.d(TAG, "MediaProjection permission granted")
        } else {
            clearProjectionPermission()
            Log.w(TAG, "MediaProjection permission denied or canceled")
        }

        pendingPermissionResult?.success(granted)
        pendingPermissionResult = null
    }

    override fun onDestroy() {
        pendingPermissionResult?.success(false)
        pendingPermissionResult = null
        pendingMusicPickerResult?.success(null)
        pendingMusicPickerResult = null
        musicPlayer.release()
        super.onDestroy()
    }
}
