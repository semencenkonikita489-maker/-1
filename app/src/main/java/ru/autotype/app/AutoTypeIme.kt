package ru.autotype.app

import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class AutoTypeIme : InputMethodService() {
    private val handler = Handler(Looper.getMainLooper())
    private var textToType = ""
    private var codePoints = IntArray(0)
    private var index = 0
    private var running = false
    private var paused = false
    private lateinit var status: TextView

    private val typeTask = object : Runnable {
        override fun run() {
            if (!running || paused) return
            if (index >= codePoints.size) {
                running = false
                updateStatus("Готово")
                return
            }
            val connection = currentInputConnection
            if (connection == null) {
                running = false
                updateStatus("Нет активного поля ввода")
                return
            }
            val chars = String(Character.toChars(codePoints[index]))
            connection.commitText(chars, 1)
            index++
            updateStatus("Печать: $index / ${codePoints.size}")
            val delay = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_DELAY, 80)
            handler.postDelayed(this, delay.toLong())
        }
    }

    // Android не разрешает обычным приложениям самостоятельно менять системную клавиатуру.
    // Если пользователь заранее выбрал эту IME, запуск начнётся при открытии поля редактора.
    override fun onStartInput(attribute: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_AUTO_START, false)) {
            prefs.edit().putBoolean(KEY_AUTO_START, false).apply()
            handler.postDelayed({ startTyping() }, 350L)
        }
    }

    override fun onCreateInputView(): View {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
        }
        status = TextView(this).apply {
            text = "Готов к печати"
            textSize = 14f
            setPadding(4, 4, 4, 10)
        }
        panel.addView(status)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply {
            text = "Старт"
            setOnClickListener { startTyping() }
        }, weightParams())
        row.addView(Button(this).apply {
            text = "Пауза / продолжить"
            setOnClickListener { togglePause() }
        }, weightParams())
        row.addView(Button(this).apply {
            text = "Стоп"
            setOnClickListener { stopTyping() }
        }, weightParams())
        panel.addView(row)
        return panel
    }

    private fun startTyping() {
        if (running && paused) {
            paused = false
            updateStatus("Продолжаю…")
            handler.post(typeTask)
            return
        }
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        textToType = prefs.getString(KEY_TEXT, "") ?: ""
        if (textToType.isEmpty()) {
            updateStatus("Сначала добавь текст в приложении")
            return
        }
        codePoints = textToType.codePoints().toArray()
        index = 0
        running = true
        paused = false
        updateStatus("Начинаю печать…")
        handler.removeCallbacks(typeTask)
        handler.post(typeTask)
    }

    private fun togglePause() {
        if (!running) return
        paused = !paused
        if (paused) {
            handler.removeCallbacks(typeTask)
            updateStatus("Пауза — $index / ${codePoints.size}")
        } else {
            updateStatus("Продолжаю…")
            handler.post(typeTask)
        }
    }

    private fun stopTyping() {
        running = false
        paused = false
        handler.removeCallbacks(typeTask)
        index = 0
        updateStatus("Остановлено")
    }

    private fun updateStatus(message: String) {
        if (::status.isInitialized) status.text = message
    }

    private fun weightParams() = LinearLayout.LayoutParams(0,
        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    override fun onFinishInput() {
        super.onFinishInput()
        stopTyping()
    }

    companion object {
        const val PREFS = "autotype_settings"
        const val KEY_TEXT = "text"
        const val KEY_DELAY = "delay_ms"
        const val KEY_AUTO_START = "auto_start_when_editor_opens"
    }
}
