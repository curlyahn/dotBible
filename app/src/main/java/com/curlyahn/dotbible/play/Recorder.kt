package com.curlyahn.dotbible.play

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/** 암송 구절을 내 목소리로 녹음 (닷버스에서 옮겨 옴) */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var tempFile: File? = null
    private var target: File? = null

    /** 임시 파일에 녹음하고, stop() 이 성공하면 실제 파일로 바꿉니다. */
    fun start(file: File) {
        stop(save = false)
        val tmp = File(file.parentFile, file.name + ".tmp")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioSamplingRate(44100)
        r.setAudioEncodingBitRate(96_000)
        r.setOutputFile(tmp.absolutePath)
        r.prepare()
        r.start()
        recorder = r; tempFile = tmp; target = file
    }

    /** 녹음을 멈춥니다. save=true 면 파일로 저장. 저장되면 true */
    fun stop(save: Boolean = true): Boolean {
        val r = recorder ?: return false
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess   // 너무 짧으면 stop() 이 실패함
        r.release()
        val tmp = tempFile; val dst = target
        tempFile = null; target = null
        if (tmp == null || dst == null) return false
        return if (ok && save && tmp.length() > 0) { dst.delete(); tmp.renameTo(dst) } else { tmp.delete(); false }
    }
}

/** 녹음 파일을 한 번 재생합니다. 끝까지 재생하면 true. 코루틴이 취소되면 멈춤 */
suspend fun playRecording(file: File, speed: Float): Boolean = suspendCancellableCoroutine { cont ->
    val mp = MediaPlayer()
    fun finish(ok: Boolean) {
        runCatching { mp.release() }
        if (cont.isActive) cont.resume(ok)
    }
    try {
        mp.setDataSource(file.absolutePath)
        mp.setOnCompletionListener { finish(true) }
        mp.setOnErrorListener { _, _, _ -> finish(false); true }
        mp.prepare()
        if (speed != 1f) mp.playbackParams = PlaybackParams().setSpeed(speed)
        if (!mp.isPlaying) mp.start()
    } catch (e: Exception) {
        finish(false)
    }
    cont.invokeOnCancellation { runCatching { mp.stop() }; runCatching { mp.release() } }
}
