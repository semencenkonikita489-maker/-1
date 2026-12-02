package ru.autotype.app

import android.content.Intent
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
            connection.commitText(String(Character.toChars(codePoints[index])), 1)
            index++
            updateStatus("Печать: ${index} / ${codePoints.size}")
            val delay = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_DELAY, 80)
            handler.postDelayed(this, delay.toLong())
        }
    }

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
            setPadding(8, 8, 8, 8)
        }
        status = TextView(this).apply {
            text = "Готов к печати • команды ВКР"
            textSize = 13f
            setPadding(4, 4, 4, 8)
        }
        panel.addView(status)

        val typingRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        typingRow.addView(actionButton("Старт") { startTyping() }, weightParams())
        typingRow.addView(actionButton("Пауза") { togglePause() }, weightParams())
        typingRow.addView(actionButton("Стоп") { stopTyping() }, weightParams())
        panel.addView(typingRow)

        val formatRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        formatRow1.addView(actionButton("Ж") { sendFormat(WordFormatAccessibilityService.CMD_BOLD, "Жирный") }, weightParams())
        formatRow1.addView(actionButton("К") { sendFormat(WordFormatAccessibilityService.CMD_ITALIC, "Курсив") }, weightParams())
        formatRow1.addView(actionButton("Ч") { sendFormat(WordFormatAccessibilityService.CMD_UNDERLINE, "Подчёркивание") }, weightParams())
        formatRow1.addView(actionButton("По ширине") { sendFormat(WordFormatAccessibilityService.CMD_JUSTIFY, "По ширине") }, weightParams())
        panel.addView(formatRow1)

        val formatRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        formatRow2.addView(actionButton("По центру") { sendFormat(WordFormatAccessibilityService.CMD_CENTER, "По центру") }, weightParams())
        formatRow2.addView(actionButton("Заголовок 1") { sendFormat(WordFormatAccessibilityService.CMD_HEADING1, "Заголовок 1") }, weightParams())
        formatRow2.addView(actionButton("Обычный") { sendFormat(WordFormatAccessibilityService.CMD_NORMAL, "Обычный") }, weightParams())
        panel.addView(formatRow2)
        return panel
    }

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 11f
            setOnClickListener { action() }
        }

    private fun sendFormat(command: String, label: String) {
        val intent = Intent(WordFormatAccessibilityService.ACTION_FORMAT).apply {
            setPackage(packageName)
            putExtra(WordFormatAccessibilityService.EXTRA_COMMAND, command)
        }
        sendBroadcast(intent)
        updateStatus("Команда «$label» отправлена")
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
            updateStatus("Пауза — ${index} / ${codePoints.size}")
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

    private fun weightParams() = LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    )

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
