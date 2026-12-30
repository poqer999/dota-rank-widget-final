package com.max.dotawidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.Switch
import java.io.File

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val introOverlay = findViewById<View>(R.id.intro_overlay)
        val introTop = findViewById<View>(R.id.intro_top)
        val introBottom = findViewById<View>(R.id.intro_bottom)
        val introCenterBox = findViewById<View>(R.id.intro_center_box)
        val introLabel = findViewById<TextView>(R.id.intro_label)
        val introMedalBox = findViewById<View>(R.id.intro_medal_box)
        val introMedal = findViewById<ImageView>(R.id.intro_medal)
        val introStar = findViewById<ImageView>(R.id.intro_star)

        if (savedInstanceState != null) {
            introOverlay.visibility = View.GONE
        } else {
            val medalFile = File(filesDir, "medal.png")
            val starFile = File(filesDir, "star.png")
            val medalBitmap = if (medalFile.exists()) {
                BitmapFactory.decodeFile(medalFile.absolutePath)
            } else {
                null
            }

            if (medalBitmap != null) {
                introMedal.setImageBitmap(medalBitmap)
                if (starFile.exists()) {
                    val starBitmap = BitmapFactory.decodeFile(starFile.absolutePath)
                    if (starBitmap != null) {
                        introStar.setImageBitmap(starBitmap)
                        introStar.visibility = View.VISIBLE
                    } else {
                        introStar.visibility = View.GONE
                    }
                } else {
                    introStar.visibility = View.GONE
                }
            } else {
                introMedal.setImageResource(R.drawable.ic_intro_placeholder)
                introStar.visibility = View.GONE
            }

            val prefs = getSharedPreferences("dota_prefs", Context.MODE_PRIVATE)
            val cachePrefs = getSharedPreferences("dota_cache", Context.MODE_PRIVATE)
            val playerName = prefs.getString("player_name", "")?.trim()?.ifEmpty { null }
                ?: cachePrefs.getString("player_name", "")?.trim()?.ifEmpty { null }
                ?: cachePrefs.getString("name", "")?.trim()?.ifEmpty { null }
            val rankText = prefs.getString("rank_text", "")?.trim()?.ifEmpty { null }
                ?: cachePrefs.getString("rank_text", "")?.trim()?.ifEmpty { null }
                ?: cachePrefs.getString("rank", "")?.trim()?.ifEmpty { null }

            introLabel.text = when {
                playerName != null && rankText != null -> "$playerName • $rankText"
                playerName != null -> playerName
                rankText != null -> rankText
                else -> "DOTA WIDGET"
            }

            introCenterBox.alpha = 0f
            introCenterBox.scaleX = 0.5f
            introCenterBox.scaleY = 0.5f

            introCenterBox.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(750)
                .setInterpolator(OvershootInterpolator(1.1f))

            val hideIntroRunnable = Runnable {
                introTop.animate().translationY(-introTop.height.toFloat()).setDuration(800).setInterpolator(DecelerateInterpolator(1.5f))
                introBottom.animate().translationY(introBottom.height.toFloat()).setDuration(800).setInterpolator(DecelerateInterpolator(1.5f))
                introCenterBox.animate()
                    .alpha(0f)
                    .scaleX(1.15f)
                    .scaleY(1.15f)
                    .setDuration(550)
                    .withEndAction { introOverlay.visibility = View.GONE }
            }

            introOverlay.postDelayed(hideIntroRunnable, 1350)

            introOverlay.setOnClickListener {
                introOverlay.removeCallbacks(hideIntroRunnable)
                introTop.animate().cancel()
                introBottom.animate().cancel()
                introCenterBox.animate().cancel()
                introOverlay.visibility = View.GONE
            }
        }

        val prefs = getSharedPreferences("dota_prefs", Context.MODE_PRIVATE)

        val previewBg = findViewById<LinearLayout>(R.id.preview_bg)
        val previewAvatar = findViewById<TextView>(R.id.preview_avatar)
        val previewName = findViewById<TextView>(R.id.preview_name)
        val previewRank = findViewById<TextView>(R.id.preview_rank)
        val previewStats = findViewById<TextView>(R.id.preview_stats)
        val previewMedal = findViewById<TextView>(R.id.preview_medal)

        val rgLayoutStyle = findViewById<RadioGroup>(R.id.rg_layout_style)
        val etAccountId = findViewById<EditText>(R.id.et_account_id)
        val tvAlphaLabel = findViewById<TextView>(R.id.tv_alpha_label)
        val sbAlpha = findViewById<SeekBar>(R.id.sb_alpha)
        val rgColor = findViewById<RadioGroup>(R.id.rg_color)
        val rgTap = findViewById<RadioGroup>(R.id.rg_tap)
        val cbAvatar = findViewById<CheckBox>(R.id.cb_avatar)
        val cbName = findViewById<CheckBox>(R.id.cb_name)
        val cbRank = findViewById<CheckBox>(R.id.cb_rank)
        val cbStats = findViewById<CheckBox>(R.id.cb_stats)
        val cbMedal = findViewById<CheckBox>(R.id.cb_medal)
        val cbRecent = findViewById<CheckBox>(R.id.cb_recent)
        val rgFormStyle = findViewById<RadioGroup>(R.id.rg_form_style)
        val cbHeroes = findViewById<CheckBox>(R.id.cb_heroes)
        val cbFlip = findViewById<CheckBox>(R.id.cb_flip)
        val rgSize = findViewById<RadioGroup>(R.id.rg_size)
        val btnSave = findViewById<Button>(R.id.btn_save)

        when (prefs.getString("layout_style", "classic")) {
            "compact" -> rgLayoutStyle.check(R.id.rb_layout_compact)
            "card" -> rgLayoutStyle.check(R.id.rb_layout_card)
            else -> rgLayoutStyle.check(R.id.rb_layout_classic)
        }

        etAccountId.setText(prefs.getString("account_id", "1209989684"))
        val savedAlpha = prefs.getInt("bg_alpha", 85)
        sbAlpha.progress = savedAlpha
        tvAlphaLabel.text = "Непрозрачность фона: $savedAlpha%"

        when (prefs.getString("accent_color", "#FFE54D35")) {
            "#FFFFC107" -> rgColor.check(R.id.rb_color_gold)
            "#FF4FC3F7" -> rgColor.check(R.id.rb_color_cyan)
            "#FFFFFFFF" -> rgColor.check(R.id.rb_color_white)
            else -> rgColor.check(R.id.rb_color_red)
        }

        if (prefs.getString("tap_action", "refresh") == "settings") {
            rgTap.check(R.id.rb_tap_settings)
        } else {
            rgTap.check(R.id.rb_tap_refresh)
        }

        cbAvatar.isChecked = prefs.getBoolean("show_avatar", true)
        cbName.isChecked = prefs.getBoolean("show_name", true)
        cbRank.isChecked = prefs.getBoolean("show_rank", true)
        cbStats.isChecked = prefs.getBoolean("show_stats", true)
        cbMedal.isChecked = prefs.getBoolean("show_medal", true)
        cbRecent.isChecked = prefs.getBoolean("show_recent", true)
        cbHeroes.isChecked = prefs.getBoolean("show_heroes", true)
        cbFlip.isChecked = prefs.getBoolean("enable_flip", true)
        
        when (prefs.getString("form_style", "text")) {
            "dots" -> rgFormStyle.check(R.id.rb_form_dots)
            "sparkline" -> rgFormStyle.check(R.id.rb_form_sparkline)
            else -> rgFormStyle.check(R.id.rb_form_text)
        }

        when (prefs.getString("size_preset", "medium")) {
            "small" -> rgSize.check(R.id.rb_small)
            "large" -> rgSize.check(R.id.rb_large)
            else -> rgSize.check(R.id.rb_medium)
        }

        fun getSelectedColorHex(): String {
            return when (rgColor.checkedRadioButtonId) {
                R.id.rb_color_gold -> "#FFFFC107"
                R.id.rb_color_cyan -> "#FF4FC3F7"
                R.id.rb_color_white -> "#FFFFFFFF"
                else -> "#FFE54D35"
            }
        }

        fun updatePreview() {
            val alpha255 = (sbAlpha.progress * 255) / 100
            previewBg.setBackgroundColor(Color.argb(alpha255, 18, 21, 28))
            previewRank.setTextColor(Color.parseColor(getSelectedColorHex()))

            previewAvatar.visibility = if (cbAvatar.isChecked) View.VISIBLE else View.GONE
            previewName.visibility = if (cbName.isChecked) View.VISIBLE else View.GONE
            previewRank.visibility = if (cbRank.isChecked) View.VISIBLE else View.GONE
            previewStats.visibility = if (cbStats.isChecked) View.VISIBLE else View.GONE
            previewMedal.visibility = if (cbMedal.isChecked) View.VISIBLE else View.GONE

            val (nameSp, rankSp, statsSp) = when (rgSize.checkedRadioButtonId) {
                R.id.rb_small -> Triple(9f, 15f, 9f)
                R.id.rb_large -> Triple(13f, 23f, 13f)
                else -> Triple(11f, 19f, 11f)
            }
            previewName.textSize = nameSp
            previewRank.textSize = rankSp
            previewStats.textSize = statsSp
        }

        updatePreview()

        sbAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvAlphaLabel.text = "Непрозрачность фона: $progress%"
                updatePreview()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        rgColor.setOnCheckedChangeListener { _, _ -> updatePreview() }
        rgSize.setOnCheckedChangeListener { _, _ -> updatePreview() }
        cbAvatar.setOnCheckedChangeListener { _, _ -> updatePreview() }
        cbName.setOnCheckedChangeListener { _, _ -> updatePreview() }
        cbRank.setOnCheckedChangeListener { _, _ -> updatePreview() }
        cbStats.setOnCheckedChangeListener { _, _ -> updatePreview() }
        cbMedal.setOnCheckedChangeListener { _, _ -> updatePreview() }

        btnSave.setOnClickListener {
            val layoutStyle = when (rgLayoutStyle.checkedRadioButtonId) {
                R.id.rb_layout_compact -> "compact"
                R.id.rb_layout_card -> "card"
                else -> "classic"
            }
            val sizePreset = when (rgSize.checkedRadioButtonId) {
                R.id.rb_small -> "small"
                R.id.rb_large -> "large"
                else -> "medium"
            }
            val formStyle = when (rgFormStyle.checkedRadioButtonId) {
                R.id.rb_form_dots -> "dots"
                R.id.rb_form_sparkline -> "sparkline"
                else -> "text"
            }
            val tapAction = if (rgTap.checkedRadioButtonId == R.id.rb_tap_settings) "settings" else "refresh"
            val accId = etAccountId.text.toString().trim().ifEmpty { "1209989684" }

            prefs.edit()
                .putString("layout_style", layoutStyle)
                .putString("account_id", accId)
                .putInt("bg_alpha", sbAlpha.progress)
                .putString("accent_color", getSelectedColorHex())
                .putString("tap_action", tapAction)
                .putBoolean("show_avatar", cbAvatar.isChecked)
                .putBoolean("show_name", cbName.isChecked)
                .putBoolean("show_rank", cbRank.isChecked)
                .putBoolean("show_stats", cbStats.isChecked)
                .putBoolean("show_medal", cbMedal.isChecked)
                .putBoolean("show_recent", cbRecent.isChecked)
                .putString("form_style", formStyle)
                .putBoolean("show_heroes", cbHeroes.isChecked)
                .putString("size_preset", sizePreset)
                .putBoolean("enable_flip", cbFlip.isChecked)
                .apply()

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
