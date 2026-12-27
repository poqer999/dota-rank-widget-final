package com.max.dotawidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("dota_prefs", Context.MODE_PRIVATE)

        val etAccountId = findViewById<EditText>(R.id.et_account_id)
        val cbAvatar = findViewById<CheckBox>(R.id.cb_avatar)
        val cbName = findViewById<CheckBox>(R.id.cb_name)
        val cbRank = findViewById<CheckBox>(R.id.cb_rank)
        val cbStats = findViewById<CheckBox>(R.id.cb_stats)
        val cbMedal = findViewById<CheckBox>(R.id.cb_medal)
        val rgSize = findViewById<RadioGroup>(R.id.rg_size)
        val btnSave = findViewById<Button>(R.id.btn_save)

        // Подгружаем сохранённые настройки
        etAccountId.setText(prefs.getString("account_id", "1209989684"))
        cbAvatar.isChecked = prefs.getBoolean("show_avatar", true)
        cbName.isChecked = prefs.getBoolean("show_name", true)
        cbRank.isChecked = prefs.getBoolean("show_rank", true)
        cbStats.isChecked = prefs.getBoolean("show_stats", true)
        cbMedal.isChecked = prefs.getBoolean("show_medal", true)

        when (prefs.getString("size_preset", "medium")) {
            "small" -> rgSize.check(R.id.rb_small)
            "large" -> rgSize.check(R.id.rb_large)
            else -> rgSize.check(R.id.rb_medium)
        }

        btnSave.setOnClickListener {
            val sizePreset = when (rgSize.checkedRadioButtonId) {
                R.id.rb_small -> "small"
                R.id.rb_large -> "large"
                else -> "medium"
            }

            val accId = etAccountId.text.toString().trim().ifEmpty { "1209989684" }

            prefs.edit()
                .putString("account_id", accId)
                .putBoolean("show_avatar", cbAvatar.isChecked)
                .putBoolean("show_name", cbName.isChecked)
                .putBoolean("show_rank", cbRank.isChecked)
                .putBoolean("show_stats", cbStats.isChecked)
                .putBoolean("show_medal", cbMedal.isChecked)
                .putString("size_preset", sizePreset)
                .apply()

            // Отправляем сигнал виджету обновиться
            val manager = AppWidgetManager.getInstance(this)
            val ids = manager.getAppWidgetIds(ComponentName(this, DotaWidgetProvider::class.java))
            val updateIntent = Intent(this, DotaWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            sendBroadcast(updateIntent)

            Toast.makeText(this, "Сохранено! Виджет обновлён", Toast.LENGTH_SHORT).show()
        }
    }
}
