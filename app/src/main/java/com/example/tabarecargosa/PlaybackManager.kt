package com.example.tabarecargosa

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

object PlaybackManager {
    private var exoPlayer: ExoPlayer? = null

    fun initializePlayer(context: Context) {
        if (exoPlayer == null) {
            exoPlayer = ExoPlayer.Builder(context).build()
        }
    }
// Asumiendo que PlaybackManager sigue siendo un objeto simple con 'exoPlayer'

// 🚨 MODIFICACIÓN CRÍTICA: Cambia PlaybackManager para gestionar múltiples reproductores

    object MultiPlaybackManager {
        // Usaremos un Map para guardar un ExoPlayer por cada URI
        private val activePlayers = mutableMapOf<Uri, ExoPlayer>()

        fun playMultipleAudios(context: Context, audioUris: Collection<Uri>) {
            stopAll() // Detener todo antes de empezar

            audioUris.forEach { uri ->
                val player = ExoPlayer.Builder(context).build()
                activePlayers[uri] = player

                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.play()

                // Opcional: Liberar el reproductor cuando termine
                player.addListener(object : androidx.media3.common.Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == androidx.media3.common.Player.STATE_ENDED) {
                            player.release()
                            activePlayers.remove(uri)
                        }
                    }
                })
            }
        }

        fun stopAll() {
            activePlayers.values.forEach { it.stop() }
            activePlayers.values.forEach { it.release() }
            activePlayers.clear()

            // También aseguramos que el PlaybackManager original esté detenido, por si acaso.
            PlaybackManager.stopAudio()
        }
    }
    fun playAudio(audioUri: Uri) {
        exoPlayer?.let { player ->
            val mediaItem = MediaItem.fromUri(audioUri)
            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        }
    }

    fun pauseAudio() {
        exoPlayer?.pause()
    }

    fun stopAudio() {
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
    }

    fun releasePlayer() {
        exoPlayer?.release()
        exoPlayer = null
    }

    fun isPlaying(): Boolean {
        return exoPlayer?.isPlaying ?: false
    }

    fun getPlayer(): ExoPlayer? {
        return exoPlayer
    }
}