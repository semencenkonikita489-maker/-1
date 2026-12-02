package ru.autotype.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Управляет только видимыми элементами интерфейса Word по явной команде пользователя.
 * Названия команд зависят от версии и языка Microsoft Word.
 */
class WordFormatAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())

    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val command = intent?.getStringExtra(EXTRA_COMMAND) ?: return
            executeCommand(command)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_FORMAT)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(commandReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(commandReceiver, filter)
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean(KEY_SERVICE_READY, true).apply()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // События не записываются и не отправляются: дерево интерфейса читается
        // только в момент явного нажатия кнопки форматирования.
    }

    override fun onInterrupt() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean(KEY_SERVICE_READY, false).apply()
    }

    private fun executeCommand(command: String) {
        when (command) {
            CMD_BOLD -> clickAny(listOf("Полужирный", "Жирный", "Bold"), "Жирный")
            CMD_ITALIC -> clickAny(listOf("Курсив", "Italic"), "Курсив")
            CMD_UNDERLINE -> clickAny(listOf("Подчёркнутый", "Подчеркнутый", "Underline"), "Подчёркивание")
            CMD_JUSTIFY -> clickAny(listOf("По ширине", "Выровнять по ширине", "Justify"), "Выравнивание по ширине")
            CMD_CENTER -> clickAny(listOf("По центру", "Выровнять по центру", "Center"), "Выравнивание по центру")
            CMD_HEADING1 -> {
                if (!clickAny(listOf("Стили", "Styles"), "Открытие меню стилей")) {
                    clickAny(listOf("Главная", "Home"), "Открытие вкладки Главная")
                }
                handler.postDelayed({
                    clickAny(listOf("Заголовок 1", "Heading 1"), "Стиль Заголовок 1")
                }, 450)
            }
            CMD_NORMAL -> {
                if (!clickAny(listOf("Стили", "Styles"), "Открытие меню стилей")) {
                    clickAny(listOf("Главная", "Home"), "Открытие вкладки Главная")
                }
                handler.postDelayed({
                    clickAny(listOf("Обычный", "Normal"), "Стиль Обычный")
                }, 450)
            }
            else -> report("Неизвестная команда")
        }
    }

    private fun clickAny(labels: List<String>, description: String): Boolean {
        val root = rootInActiveWindow
        if (root == null) {
            report("Открой документ Word и панель форматирования")
            return false
        }
        val nodes = ArrayList<AccessibilityNodeInfo>()
        collectNodes(root, nodes)
        for (node in nodes) {
            val label = (node.text?.toString() ?: "") + " " +
                (node.contentDescription?.toString() ?: "")
            if (labels.any { label.contains(it, ignoreCase = true) }) {
                var target: AccessibilityNodeInfo? = node
                while (target != null) {
                    if (target.isClickable && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        report("$description: команда нажата")
                        return true
                    }
                    target = target.parent
                }
            }
        }
        report("Не нашёл «$description». Открой панель Главная/Форматирование Word")
        return false
    }

    private fun collectNodes(node: AccessibilityNodeInfo, output: MutableList<AccessibilityNodeInfo>) {
        output.add(node)
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectNodes(it, output) }
        }
    }

    private fun report(message: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_LAST_RESULT, message).apply()
    }

    override fun onDestroy() {
        try { unregisterReceiver(commandReceiver) } catch (_: Exception) {}
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean(KEY_SERVICE_READY, false).apply()
        super.onDestroy()
    }

    companion object {
        const val ACTION_FORMAT = "ru.autotype.app.ACTION_WORD_FORMAT"
        const val EXTRA_COMMAND = "command"
        const val PREFS = "autotype_settings"
        const val KEY_SERVICE_READY = "word_accessibility_ready"
        const val KEY_LAST_RESULT = "word_format_result"
        const val CMD_BOLD = "bold"
        const val CMD_ITALIC = "italic"
        const val CMD_UNDERLINE = "underline"
        const val CMD_JUSTIFY = "justify"
        const val CMD_CENTER = "center"
        const val CMD_HEADING1 = "heading1"
        const val CMD_NORMAL = "normal"
    }
}
