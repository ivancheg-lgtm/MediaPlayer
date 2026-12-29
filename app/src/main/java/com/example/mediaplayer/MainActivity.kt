package com.example.mediaplayer

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var drawingView: DrawingView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(245, 245, 245)
        window.navigationBarColor = Color.rgb(245, 245, 245)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.rgb(245, 245, 245))
        }
        val title = TextView(this).apply {
            text = "Рисовалка"
            textSize = 22f
            setTextColor(Color.rgb(25, 25, 25))
            gravity = android.view.Gravity.CENTER
            setPadding(0, dp(4), 0, dp(8))
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }
        fun toolButton(label: String, action: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }
        val undo = toolButton("Отменить") { drawingView.undo() }
        val clear = toolButton("Очистить") { drawingView.clear() }
        val save = toolButton("Сохранить") { saveDrawing() }
        toolbar.addView(undo, LinearLayout.LayoutParams(0, dp(48), 1f))
        toolbar.addView(clear, LinearLayout.LayoutParams(0, dp(48), 1f))
        toolbar.addView(save, LinearLayout.LayoutParams(0, dp(48), 1f))

        drawingView = DrawingView(this).apply {
            setBackgroundColor(Color.WHITE)
        }
        status = TextView(this).apply {
            text = "Рисуй пальцем. Линия чёрная."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            gravity = android.view.Gravity.CENTER
            setPadding(0, dp(6), 0, dp(2))
        }

        root.addView(title)
        root.addView(toolbar)
        root.addView(drawingView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply { topMargin = dp(8); bottomMargin = dp(4) })
        root.addView(status)
        setContentView(root)
    }

    private fun saveDrawing() {
        if (drawingView.width <= 0 || drawingView.height <= 0) return
        val bitmap = Bitmap.createBitmap(drawingView.width, drawingView.height, Bitmap.Config.ARGB_8888)
        drawingView.draw(Canvas(bitmap))
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Drawing_$stamp.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Risovalka")
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, "Не удалось сохранить рисунок", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Toast.makeText(this, "Сохранено в Pictures/Risovalka", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            Toast.makeText(this, "Ошибка сохранения", Toast.LENGTH_SHORT).show()
        } finally {
            bitmap.recycle()
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

private class DrawingView(context: android.content.Context) : View(context) {
    private data class Stroke(val path: Path, val paint: Paint)
    private val strokes = mutableListOf<Stroke>()
    private var currentPath: Path? = null
    private val currentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 5.5f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)
        strokes.forEach { canvas.drawPath(it.path, it.paint) }
        currentPath?.let { canvas.drawPath(it, currentPaint) }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                currentPath = Path().apply { moveTo(x, y) }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                currentPath?.quadTo(
                    (x + (event.getHistoricalX(0) ?: x)) / 2f,
                    (y + (event.getHistoricalY(0) ?: y)) / 2f, x, y
                )
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                currentPath?.let { strokes.add(Stroke(it, Paint(currentPaint))) }
                currentPath = null
                performClick()
                invalidate()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                currentPath = null
                invalidate()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun undo() {
        if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
        invalidate()
    }

    fun clear() {
        strokes.clear()
        currentPath = null
        invalidate()
    }
}
