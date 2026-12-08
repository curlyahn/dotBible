package com.curlyahn.dotbible.play

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.curlyahn.dotbible.data.Bible
import com.curlyahn.dotbible.data.ChapterRef
import com.curlyahn.dotbible.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayState(
    val playing: Boolean = false,
    val ref: ChapterRef? = null,     // 지금 읽어주는 장
    val verse: Int = 0,              // 지금 읽어주는 절 (0 = 장 제목)
    val sleepAt: Long? = null,       // 자동 꺼짐 시각
    val message: String? = null      // 소리를 못 낼 때 안내
)

/**
 * 성경을 이어서 읽어주는 플레이어 (앱 전체에 하나).
 * 한 절을 읽기 시작할 때마다 위치를 저장하므로, 언제 멈춰도 그 절부터 다시 이어 들을 수 있습니다.
 * 한 장을 끝까지 들으면 진도표에 표시하고 다음 장으로 넘어갑니다.
 */
class Player(private val context: Context, private val bible: Bible, private val store: Store) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var speaker: Speaker? = null
    private var job: Job? = null
    private var sleepJob: Job? = null

    private val _state = MutableStateFlow(PlayState())
    val state: StateFlow<PlayState> = _state.asStateFlow()

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        )
        .setOnAudioFocusChangeListener({ change ->
            // 전화가 오거나 다른 앱이 소리를 내면 멈춤 (위치는 저장되어 있음)
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
        }, Handler(Looper.getMainLooper()))
        .build()

    /** 지금 설정된 엔진의 Speaker. 엔진이 바뀌면 새로 만듭니다. 따로 안 고르면 구글 엔진(있을 때) */
    fun speaker(): Speaker {
        val engine = store.voice.value.engine ?: Speaker.GOOGLE_ENGINE.takeIf { installed(it) }
        speaker?.let { if (it.enginePackage == engine) return it }
        speaker?.shutdown()
        return Speaker(context, engine).also { speaker = it }
    }

    private fun installed(pkg: String) =
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    /** 마지막으로 듣던 절부터 이어서 */
    fun resume() {
        val p = store.position.value
        play(p.ref, p.verse)
    }

    fun toggle() = if (_state.value.playing) pause() else resume()

    fun play(start: ChapterRef, startVerse: Int = 1) {
        job?.cancel()
        speaker?.stop()
        audio.requestAudioFocus(focusRequest)
        _state.value = _state.value.copy(playing = true, ref = start, verse = startVerse, message = null)
        store.savePosition(start.book, start.chapter, startVerse)
        PlaybackService.start(context)

        job = scope.launch {
            var ref: ChapterRef? = start
            var from = startVerse
            while (ref != null && isActive) {
                val current: ChapterRef = ref
                val verses = withContext(Dispatchers.IO) { bible.verses(current.book, current.chapter) }
                val voice = store.voice.value

                // 장의 처음부터 들을 때는 "창세기 1장" 하고 제목을 먼저 읽어줌
                if (from <= 1) {
                    _state.value = _state.value.copy(ref = current, verse = 0)
                    if (!speaker().speak(bible.title(current), voice)) { failed(); return@launch }
                    delay(voice.verseGapMs.toLong() + 300)
                }
                for (v in verses) {
                    if (v.number < from) continue
                    _state.value = _state.value.copy(ref = current, verse = v.number)
                    store.savePosition(current.book, current.chapter, v.number)
                    if (!speaker().speak(v.text, store.voice.value)) { failed(); return@launch }
                    delay(store.voice.value.verseGapMs.toLong())
                }

                // 한 장을 끝까지 들음 → 진도 표시, 다음 장으로
                store.markDone(current)
                val next = bible.next(current)
                if (next == null) {
                    store.savePosition(1, 1, 1)
                    _state.value = _state.value.copy(message = "요한계시록까지 모두 들으셨어요!")
                } else {
                    store.savePosition(next.book, next.chapter, 1)
                    delay(1200)
                }
                ref = next
                from = 1
            }
            stopInternal()
        }
    }

    fun pause() {
        job?.cancel(); job = null
        speaker?.stop()
        stopInternal()
    }

    fun nextChapter() {
        val cur = _state.value.ref ?: store.position.value.ref
        bible.next(cur)?.let { play(it, 1) }
    }

    fun previousChapter() {
        val cur = _state.value.ref ?: store.position.value.ref
        bible.previous(cur)?.let { play(it, 1) }
    }

    /** minutes 분 뒤 자동으로 멈춤. null 이면 끄기 */
    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel(); sleepJob = null
        if (minutes == null) {
            _state.value = _state.value.copy(sleepAt = null); return
        }
        val at = System.currentTimeMillis() + minutes * 60_000L
        _state.value = _state.value.copy(sleepAt = at)
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            _state.value = _state.value.copy(sleepAt = null)
            pause()
        }
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    private fun failed() {
        speaker?.stop()
        _state.value = _state.value.copy(
            message = "소리를 낼 수 없어요. 설정 → 목소리에서 음성을 확인해 주세요."
        )
        stopInternal()
    }

    private fun stopInternal() {
        sleepJob?.cancel(); sleepJob = null
        audio.abandonAudioFocusRequest(focusRequest)
        _state.value = _state.value.copy(playing = false, sleepAt = null)
        // 서비스는 끄지 않음: 알림창에 '재생' 버튼이 남아 거기서 이어 들을 수 있게 (알림을 밀면 끝남)
    }
}
