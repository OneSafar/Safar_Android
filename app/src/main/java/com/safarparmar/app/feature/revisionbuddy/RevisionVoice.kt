package com.safarparmar.app.feature.revisionbuddy

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.safarparmar.app.R
import java.io.File
import java.util.UUID

/** Voice notes live on the phone only, one small .m4a per revision, never uploaded. */
internal object RevisionVoiceFiles {
    const val MAX_MILLIS = 60_000
    private val safeName = Regex("^[0-9a-f-]{36}\\.m4a$")

    fun dir(context: Context) = File(context.filesDir, "revision_voice").apply { mkdirs() }
    fun newName() = "${UUID.randomUUID()}.m4a"

    /** Resolves a stored name to its file, refusing anything that isn't one of ours. */
    fun file(context: Context, name: String?): File? =
        name?.takeIf { safeName.matches(it) }?.let { File(dir(context), it) }

    fun exists(context: Context, name: String?) = file(context, name)?.let { it.isFile && it.length() > 0 } == true

    fun delete(context: Context, name: String?) { file(context, name)?.delete() }

    fun durationMillis(context: Context, name: String?): Long? {
        val file = file(context, name)?.takeIf { it.isFile } ?: return null
        return runCatching {
            MediaMetadataRetriever().run {
                try { setDataSource(file.path); extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() }
                finally { release() }
            }
        }.getOrNull()
    }

    /** Drafts left behind by an editor that was closed without saving. */
    fun deleteOrphans(context: Context, keep: Set<String>, olderThanMillis: Long = 24 * 60 * 60_000L) {
        val cutoff = System.currentTimeMillis() - olderThanMillis
        dir(context).listFiles()?.forEach { if (it.name !in keep && it.lastModified() < cutoff) it.delete() }
    }
}

internal fun formatVoiceLength(millis: Long): String {
    val seconds = (millis / 1000).coerceAtLeast(1)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/** Records one note, stopping on its own at the one-minute cap. */
internal class RevisionVoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    var recordingName: String? = null
        private set

    fun start(onLimit: () -> Unit): Boolean {
        stop(discard = true)
        val name = RevisionVoiceFiles.newName()
        val file = RevisionVoiceFiles.file(context, name) ?: return false
        val next = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setAudioEncodingBitRate(64_000)
            next.setAudioSamplingRate(44_100)
            next.setMaxDuration(RevisionVoiceFiles.MAX_MILLIS)
            next.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) onLimit() }
            next.setOutputFile(file.path)
            next.prepare()
            next.start()
            recorder = next
            recordingName = name
            true
        } catch (error: Exception) {
            Log.w("RevisionBuddy", "Could not start recording", error)
            next.release()
            file.delete()
            false
        }
    }

    /** Returns the saved note's name, or null when nothing usable was recorded. */
    fun stop(discard: Boolean = false): String? {
        val active = recorder ?: return null
        val name = recordingName
        recorder = null
        recordingName = null
        val ok = runCatching { active.stop() }.isSuccess // fails when stopped almost at once
        active.release()
        if (!ok || discard || !RevisionVoiceFiles.exists(context, name)) {
            RevisionVoiceFiles.delete(context, name)
            return null
        }
        return name
    }
}

/** Speech-tuned playback that briefly lowers music and lets go when done. */
internal class RevisionVoicePlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private val audio get() = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    val playing get() = player?.isPlaying == true

    fun play(name: String?, onDone: () -> Unit): Boolean {
        stop()
        val file = RevisionVoiceFiles.file(context, name)?.takeIf { it.isFile } ?: return false
        return try {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes).build()
            audio.requestAudioFocus(request)
            focus = request
            player = MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(file.path)
                setOnCompletionListener { stop(); onDone() }
                setOnErrorListener { _, _, _ -> stop(); onDone(); true }
                prepare()
                start()
            }
            true
        } catch (error: Exception) {
            Log.w("RevisionBuddy", "Could not play note", error)
            stop()
            false
        }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
    }
}

/**
 * Plays a note from the reminder's "Play note" button without opening the app. A media
 * foreground service, so a one-minute note isn't cut off when the screen is off.
 */
class RevisionVoiceService : Service() {
    private lateinit var player: RevisionVoicePlayer

    override fun onCreate() {
        super.onCreate()
        player = RevisionVoicePlayer(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val name = intent?.getStringExtra(EXTRA_NOTE)
        val topic = intent?.getStringExtra(EXTRA_TOPIC).orEmpty()
        // Every start must go to the foreground first, even one that only stops.
        ServiceCompat.startForeground(this, NOTIFICATION_ID, playingNotification(topic),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        if (intent?.action != ACTION_PLAY || !player.play(name) { finish() }) finish()
        return START_NOT_STICKY
    }

    private fun finish() {
        player.stop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        player.stop()
        super.onDestroy()
    }

    private fun playingNotification(topic: String) = run {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL,
                getString(R.string.revision_buddy_voice_channel), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }
        val stop = PendingIntent.getForegroundService(this, 1,
            Intent(this, RevisionVoiceService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_safar_notification_sparkle)
            .setContentTitle(getString(R.string.revision_buddy_voice_playing))
            .setContentText(topic)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.revision_buddy_voice_stop), stop)
            .build()
    }

    companion object {
        private const val CHANNEL = "revision_voice_playback"
        private const val NOTIFICATION_ID = 0x7e51
        private const val ACTION_PLAY = "com.safar.revision.voice.play"
        private const val ACTION_STOP = "com.safar.revision.voice.stop"
        private const val EXTRA_NOTE = "note"
        private const val EXTRA_TOPIC = "topic"

        internal fun playIntent(context: Context, row: Revision): PendingIntent = PendingIntent.getForegroundService(
            context, "voice:${row.id}".hashCode(),
            Intent(context, RevisionVoiceService::class.java).setAction(ACTION_PLAY)
                .putExtra(EXTRA_NOTE, row.voiceNote).putExtra(EXTRA_TOPIC, row.displayTopic),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
