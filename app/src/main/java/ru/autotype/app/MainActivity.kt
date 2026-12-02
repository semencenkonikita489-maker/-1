package ru.autotype.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var text: EditText
    private lateinit var speedLabel: TextView
    private var delayMs = 80

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(AutoTypeIme.PREFS, Context.MODE_PRIVATE)
        delayMs = prefs.getInt(AutoTypeIme.KEY_DELAY, 80)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
        }
        layout.addView(TextView(this).apply {
            text = "Автопечатник — режим ВКР"
            textSize = 24f
        })
        layout.addView(TextView(this).apply {
            text = "Вставь текст или загрузи .txt-файл. В Word выбери клавиатуру «Автопечатник». Кнопки ВКР на клавиатуре отправляют команды форматирования в Word."
            textSize = 15f
            setPadding(0, 12, 0, 16)
        })

        text = EditText(this).apply {
            hint = "Текст для перепечатывания…"
            gravity = android.view.Gravity.TOP
            minLines = 8
            setText(prefs.getString(AutoTypeIme.KEY_TEXT, ""))
        }
        layout.addView(text, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        layout.addView(TextView(this).apply { text = "Скорость печати" })
        speedLabel = TextView(this)
        updateSpeedLabel()
        layout.addView(speedLabel)

        layout.addView(SeekBar(this).apply {
            max = 495
            progress = (500 - delayMs).coerceIn(5, 495)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    delayMs = (500 - progress).coerceAtLeast(5)
                    updateSpeedLabel()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    prefs.edit().putInt(AutoTypeIme.KEY_DELAY, delayMs).apply()
                }
            })
        })

        layout.addView(Button(this).apply {
            text = "Загрузить текстовый файл"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/*"
                }
                startActivityForResult(intent, REQUEST_FILE)
            }
        })
        layout.addView(Button(this).apply {
            text = "Открыть настройки форматирования Word"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                Toast.makeText(this@MainActivity,
                    "Найди «Автопечатник — форматирование Word» и включи службу вручную.",
                    Toast.LENGTH_LONG).show()
            }
        })
        layout.addView(Button(this).apply {
            text = "Открыть Word и печатать"
            setOnClickListener {
                saveText()
                prefs.edit().putBoolean(AutoTypeIme.KEY_AUTO_START, true).apply()
                val launch = packageManager.getLaunchIntentForPackage("com.microsoft.office.word")
                if (launch != null) {
                    startActivity(launch)
                    Toast.makeText(this@MainActivity,
                        "Word открыт. Выбери документ и коснись места ввода.",
                        Toast.LENGTH_LONG).show()
                } else {
                    prefs.edit().putBoolean(AutoTypeIme.KEY_AUTO_START, false).apply()
                    Toast.makeText(this@MainActivity,
                        "Microsoft Word не найден. Установи Word или открой его вручную.",
                        Toast.LENGTH_LONG).show()
                }
            }
        })
        layout.addView(Button(this).apply {
            text = "Выбрать клавиатуру «Автопечатник»"
            setOnClickListener {
                saveText()
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
        })
        setContentView(layout)
    }

    private fun updateSpeedLabel() {
        speedLabel.text = "Пауза между символами: ${delayMs} мс"
    }

    private fun saveText() {
        getSharedPreferences(AutoTypeIme.PREFS, Context.MODE_PRIVATE).edit()
            .putString(AutoTypeIme.KEY_TEXT, text.text.toString())
            .putInt(AutoTypeIme.KEY_DELAY, delayMs)
            .apply()
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_FILE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    text.setText(it.readText())
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Не удалось прочитать файл: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object { private const val REQUEST_FILE = 41 }
}
