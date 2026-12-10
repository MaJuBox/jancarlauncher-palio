package com.rocha.jancarlauncher.media

import android.content.Context
import android.media.audiofx.Equalizer
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Uma faixa de áudio local (música do aparelho). */
data class Track(val uri: android.net.Uri, val title: String, val artist: String)

/** Estado do player de áudio embutido (rádio + música local), para as telas observarem. */
data class BuiltinAudioState(
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val title: String? = null,
    val subtitle: String? = null,
    val error: String? = null,
    val volume: Float = 1f,
)

/** Uma banda do equalizador (frequência central em Hz, nível em dB). */
data class EqBand(val index: Int, val centerHz: Int, val levelDb: Float, val minDb: Float, val maxDb: Float)

/** Estado do equalizador, ou null quando não dá para ligar (nada tocou ainda). */
data class EqState(
    val enabled: Boolean,
    val bands: List<EqBand>,
    val presets: List<String>,
    val presetIndex: Int,
)

/**
 * Player de áudio embutido do Mya Car (rádio por internet + música local): uma única instância no app
 * (ver JancarApp), para a rádio e a música não tocarem ao mesmo tempo. O vídeo tem player próprio (a tela
 * dele para este aqui ao abrir). Sem serviço em segundo plano: o áudio para ao sair do app.
 */
class BuiltinAudioPlayer(context: Context) {
    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    private val _state = MutableStateFlow(BuiltinAudioState())
    val state: StateFlow<BuiltinAudioState> = _state.asStateFlow()

    /** Estação de rádio tocando agora (null = música local ou parado). */
    var currentRadio: RadioStation? = null
        private set

    private var queue: List<Track> = emptyList()
    private var queueIndex: Int = -1

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) = updateState()
        override fun onIsPlayingChanged(isPlaying: Boolean) = updateState()
        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                error = "Não consegui tocar. Verifique a internet e tente de novo.",
            )
        }
    }

    init {
        player.addListener(listener)
    }

    /** Toca uma estação de rádio (stream por internet). */
    fun playRadio(station: RadioStation) {
        currentRadio = station
        queue = emptyList()
        queueIndex = -1
        _state.value = _state.value.copy(
            isLoading = true,
            error = null,
            title = station.name,
            subtitle = "Rádio pela internet",
        )
        player.setMediaItem(MediaItem.fromUri(station.url))
        player.prepare()
        player.play()
    }

    /** Toca a lista de músicas a partir de [index]. */
    fun playQueue(tracks: List<Track>, index: Int) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        currentRadio = null
        queue = tracks
        playTrackAt(index)
    }

    private fun playTrackAt(index: Int) {
        val track = queue.getOrNull(index) ?: return
        queueIndex = index
        _state.value = _state.value.copy(
            isLoading = true,
            error = null,
            title = track.title,
            subtitle = track.artist,
        )
        val metadata = MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).build()
        player.setMediaItem(MediaItem.Builder().setUri(track.uri).setMediaMetadata(metadata).build())
        player.prepare()
        player.play()
    }

    /** Pausa ou retoma o que estava tocando. */
    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
            return
        }
        // Parado depois de um stop(): o item continua na lista, é só preparar e tocar.
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }

    /** Próxima música da lista (na rádio, não faz nada). */
    fun next() {
        if (queueIndex + 1 < queue.size) playTrackAt(queueIndex + 1)
    }

    /** Anterior: volta ao começo se já tocou mais de 3 s, senão vai para a faixa anterior. */
    fun previous() {
        if (player.currentPosition > 3_000) {
            player.seekTo(0)
            return
        }
        if (queueIndex - 1 >= 0) playTrackAt(queueIndex - 1)
    }

    /** Para tudo (a rádio/música não retoma sozinha). */
    fun stop() {
        player.stop()
        currentRadio = null
        queueIndex = -1
        _state.value = BuiltinAudioState(volume = _state.value.volume)
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        player.volume = v
        _state.value = _state.value.copy(volume = v)
    }

    private fun updateState() {
        val s = player.playbackState
        _state.value = _state.value.copy(
            isPlaying = player.isPlaying,
            isLoading = s == Player.STATE_BUFFERING,
            volume = player.volume,
            error = if (s == Player.STATE_READY || s == Player.STATE_BUFFERING) null else _state.value.error,
        )
    }

    // ---- Equalizador (android.media.audiofx.Equalizer na sessão de áudio deste player) ----

    private var equalizer: Equalizer? = null
    private var eqEnabled: Boolean = false

    /**
     * Estado do equalizador, ou null quando ainda não dá para ligar: a sessão de áudio só existe depois
     * que algo tocou pela primeira vez (toque uma música ou rádio primeiro).
     */
    fun eqState(): EqState? {
        val session = player.audioSessionId
        if (session == C.AUDIO_SESSION_ID_UNSET) return null
        val eq = equalizer ?: runCatching {
            Equalizer(0, session).also { it.enabled = eqEnabled }
        }.getOrNull() ?: return null
        equalizer = eq
        val range = eq.bandLevelRange
        val minDb = range[0] / 100f
        val maxDb = range[1] / 100f
        val bands = (0 until eq.numberOfBands.toInt()).map { i ->
            EqBand(
                index = i,
                centerHz = eq.getCenterFreq(i.toShort()) / 1000,
                levelDb = eq.getBandLevel(i.toShort()) / 100f,
                minDb = minDb,
                maxDb = maxDb,
            )
        }
        val presets = (0 until eq.numberOfPresets.toInt()).map { eq.getPresetName(it.toShort()) }
        return EqState(eq.enabled, bands, presets, eq.currentPreset.toInt())
    }

    fun setEqEnabled(on: Boolean) {
        eqEnabled = on
        equalizer?.enabled = on
    }

    fun setEqBandLevel(band: Int, levelDb: Float) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val level = (levelDb * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort()
        eq.setBandLevel(band.toShort(), level)
    }

    fun useEqPreset(index: Int) {
        equalizer?.usePreset(index.toShort())
    }
}
