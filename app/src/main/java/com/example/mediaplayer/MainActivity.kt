package com.example.mediaplayer

import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import jcifs.CIFSContext
import jcifs.context.SingletonContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import jcifs.smb.SmbFileInputStream
import java.io.IOException

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView

    private val openVideo = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { playLocalVideo(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 6, 10, 6)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "Media Player"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 6)
        }

        playerView = PlayerView(this).apply {
            useController = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(205)
            )
        }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val openButton = Button(this).apply {
            text = "Файл"
            isAllCaps = false
            setOnClickListener {
                openVideo.launch(arrayOf("video/*", "application/x-matroska", "video/x-matroska"))
            }
        }

        val smbButton = Button(this).apply {
            text = "Сетевой SMB"
            isAllCaps = false
            setOnClickListener { showSmbDialog() }
        }

        buttons.addView(openButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        buttons.addView(smbButton, LinearLayout.LayoutParams(0, dp(48), 1f))

        status = TextView(this).apply {
            text = "Выберите видео MP4/MKV или откройте SMB"
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 3, 0, 3)
        }

        root.addView(title)
        root.addView(playerView)
        root.addView(buttons)
        root.addView(status)
        setContentView(root)

        player = ExoPlayer.Builder(this).build().also { exo ->
            playerView.player = exo
            exo.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    status.text = "Ошибка воспроизведения: ${error.errorCodeName}"
                }
            })
        }
    }

    private fun showSmbDialog() {
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val address = EditText(this).apply {
            hint = "smb://192.168.1.10/Video/movie.mkv"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            singleLine = true
        }
        val username = EditText(this).apply {
            hint = "Имя пользователя (можно пустым)"
            singleLine = true
        }
        val password = EditText(this).apply {
            hint = "Пароль (можно пустым)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            singleLine = true
        }
        fields.addView(address)
        fields.addView(username)
        fields.addView(password)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Видео с SMB-сервера")
            .setMessage("Укажи полный SMB-адрес файла и данные доступа.")
            .setView(fields)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Открыть", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val smbUrl = address.text.toString().trim()
                if (!smbUrl.startsWith("smb://", ignoreCase = true)) {
                    address.error = "Адрес должен начинаться с smb://"
                    return@setOnClickListener
                }
                if (smbUrl.endsWith("/")) {
                    address.error = "Укажи путь к видеофайлу, а не только папку"
                    return@setOnClickListener
                }
                dialog.dismiss()
                playSmbVideo(smbUrl, username.text.toString(), password.text.toString())
            }
        }
        dialog.show()
    }

    private fun playLocalVideo(uri: Uri) {
        status.text = "Открываю локальный файл…"
        val item = MediaItem.fromUri(uri)
        player?.setMediaItem(item)
        player?.prepare()
        player?.playWhenReady = true
    }

    private fun playSmbVideo(url: String, user: String, pass: String) {
        try {
            val base = SingletonContext.getInstance()
            val context: CIFSContext = base.withCredentials(
                NtlmPasswordAuthenticator("", user, pass)
            )
            val uri = Uri.parse(url)
            val mediaItem = MediaItem.fromUri(uri)
            val source = ProgressiveMediaSource.Factory(SmbDataSource.Factory(context))
                .createMediaSource(mediaItem)
            status.text = "Подключаюсь к SMB-серверу…"
            player?.setMediaSource(source)
            player?.prepare()
            player?.playWhenReady = true
        } catch (e: Exception) {
            status.text = "Не удалось подключиться: ${e.message ?: "проверь адрес и доступ"}"
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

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

private class SmbDataSource(private val context: CIFSContext) : BaseDataSource(true) {
    private var input: SmbFileInputStream? = null
    private var currentUri: Uri? = null
    private var bytesRemaining: Long = 0L
    private var transferOpen = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val file = SmbFile(dataSpec.uri.toString(), context)
        val totalLength = file.length()
        val stream = SmbFileInputStream(file)
        input = stream

        var toSkip = dataSpec.position
        while (toSkip > 0) {
            val skipped = stream.skip(toSkip)
            if (skipped > 0) {
                toSkip -= skipped
            } else {
                if (stream.read() == -1) throw IOException("Не удалось перейти к позиции файла")
                toSkip--
            }
        }

        val available = (totalLength - dataSpec.position).coerceAtLeast(0L)
        bytesRemaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            available
        } else {
            minOf(available, dataSpec.length)
        }
        currentUri = dataSpec.uri
        transferStarted(dataSpec)
        transferOpen = true
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val count = minOf(length.toLong(), bytesRemaining).toInt()
        val read = input?.read(buffer, offset, count) ?: C.RESULT_END_OF_INPUT
        if (read == -1) return C.RESULT_END_OF_INPUT
        bytesRemaining -= read.toLong()
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        try {
            input?.close()
        } finally {
            input = null
            currentUri = null
            bytesRemaining = 0L
            if (transferOpen) {
                transferOpen = false
                transferEnded()
            }
        }
    }

    class Factory(private val context: CIFSContext) : androidx.media3.datasource.DataSource.Factory {
        override fun createDataSource(): androidx.media3.datasource.DataSource =
            SmbDataSource(context)
    }
}
