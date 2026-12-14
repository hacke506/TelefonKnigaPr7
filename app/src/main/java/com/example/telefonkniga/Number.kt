package com.example.telefonkniga

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class Number : AppCompatActivity() {

    private lateinit var editTextNumber: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_number) // Проверьте, чтобы имя файла в res/layout совпадало

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        editTextNumber = findViewById(R.id.editTextNameNumber)
        findViewById<Button>(R.id.deleteDialedDigit).setOnClickListener {
            val number = editTextNumber.text
            val cursor = editTextNumber.selectionEnd.takeIf { it >= 0 } ?: number.length
            if (cursor > 0) {
                val previous = Character.offsetByCodePoints(number, cursor, -1)
                number.delete(previous, cursor)
                editTextNumber.setSelection(previous)
            }
        }

        // Сопоставляем ID кнопок из вашей разметки с цифрами и символами
        val numberButtons = mapOf(
            R.id.button7 to "1",
            R.id.button8 to "2",
            R.id.button9 to "3",
            R.id.button12 to "4",
            R.id.button10 to "5",
            R.id.button11 to "6",
            R.id.button18 to "7",
            R.id.button13 to "8",
            R.id.button14 to "9",
            R.id.button17 to "*",
            R.id.button16 to "0",
            R.id.button15 to "#"
        )

        // Назначаем нажатие для каждой цифры
        for ((buttonId, symbol) in numberButtons) {
            findViewById<Button>(buttonId).setOnClickListener {
                editTextNumber.append(symbol)
            }
        }

        // Долгое нажатие на кнопку "0" (button16) вводит символ "+"
        findViewById<Button>(R.id.button16).setOnLongClickListener {
            editTextNumber.append("+")
            true
        }

        // Кнопка "Позвонить" (button21)
        findViewById<Button>(R.id.button21).setOnClickListener {
            val phoneNumber = editTextNumber.text.toString().trim()
            if (phoneNumber.isNotEmpty()) {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber"))
                startActivity(dialIntent)
            } else {
                Toast.makeText(this, "Введите номер телефона", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.button19).setOnClickListener {
            finish()
        }
    }
}






