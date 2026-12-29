package com.example.mediaplayer

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView

    private val openVideo = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { playVideo(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "Media Player"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }

        playerView = PlayerView(this).apply {
            useController = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        val openButton = Button(this).apply {
            text = "Открыть видео"
            setOnClickListener {
                openVideo.launch(arrayOf("video/*", "application/x-matroska", "video/x-matroska"))
            }
        }

        status = TextView(this).apply {
            text = "Выберите видеофайл MP4 или MKV"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 8)
        }

        root.addView(title)
        root.addView(playerView)
        root.addView(openButton)
        root.addView(status)
        setContentView(root)
    }

    private fun playVideo(uri: Uri) {
        val exoPlayer = player ?: ExoPlayer.Builder(this).build().also {
            player = it
            playerView.player = it
        }
        status.text = "Воспроизведение"
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        playerView.player = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
