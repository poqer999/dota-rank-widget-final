package com.max.dotawidget

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.ViewFlipper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private var currentVfBottom: ViewFlipper? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            findViewById<View>(R.id.ember_particles_view)?.setRenderEffect(
                RenderEffect.createBlurEffect(18f, 18f, Shader.TileMode.CLAMP)
            )
        }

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
                .withLayer()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(850)
                .setInterpolator(OvershootInterpolator(1.08f))

            val hideIntroRunnable = Runnable {
                introTop.animate().withLayer().translationY(-introTop.height.toFloat()).setDuration(1050).setInterpolator(DecelerateInterpolator(1.6f))
                    .withEndAction { introOverlay.visibility = View.GONE }
                introBottom.animate().withLayer().translationY(introBottom.height.toFloat()).setDuration(1050).setInterpolator(DecelerateInterpolator(1.6f))
                introCenterBox.animate().withLayer()
                    .alpha(0f)
                    .scaleX(1.08f)
                    .scaleY(1.08f)
                    .setDuration(750)
                    .setInterpolator(DecelerateInterpolator(1.5f))
            }

            introOverlay.postDelayed(hideIntroRunnable, 1650)

            introOverlay.setOnClickListener {
                introOverlay.removeCallbacks(hideIntroRunnable)
                introTop.animate().cancel()
                introBottom.animate().cancel()
                introCenterBox.animate().cancel()
                introOverlay.visibility = View.GONE
            }
        }

        val prefs = getSharedPreferences("dota_prefs", Context.MODE_PRIVATE)

        val previewContainer = findViewById<FrameLayout>(R.id.preview_container)
        val previewOverlay = findViewById<FrameLayout>(R.id.preview_overlay)
        val overlayPreviewContainer = findViewById<FrameLayout>(R.id.preview_container_overlay)
        val fabPreview = findViewById<View>(R.id.fab_preview)
        val fabPreviewGlow = findViewById<View>(R.id.fab_preview_glow)
        val mainScroll = findViewById<ScrollView>(R.id.main_scroll)
        val cardPreview = findViewById<View>(R.id.card_preview)

        fabPreview.alpha = 0f
        fabPreview.scaleX = 0.25f
        fabPreview.scaleY = 0.25f
        fabPreview.visibility = View.INVISIBLE
        fabPreview.isClickable = false

        fabPreviewGlow.alpha = 0f
        fabPreviewGlow.scaleX = 0.25f
        fabPreviewGlow.scaleY = 0.25f
        fabPreviewGlow.visibility = View.INVISIBLE
        fabPreviewGlow.isClickable = false

        mainScroll.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val triggerDistancePx = cardPreview.height.toFloat().takeIf { it > 0f } ?: (160f * resources.displayMetrics.density)
            val progress = (scrollY / triggerDistancePx).coerceIn(0f, 1f)

            cardPreview.alpha = 1f - progress
            cardPreview.scaleX = 1f - 0.35f * progress
            cardPreview.scaleY = 1f - 0.35f * progress
            cardPreview.translationX = 80f * progress
            cardPreview.translationY = 40f * progress

            val fabScale = 0.25f + 0.75f * progress

            fabPreview.alpha = progress
            fabPreview.scaleX = fabScale
            fabPreview.scaleY = fabScale
            fabPreview.isClickable = progress > 0.5f
            fabPreview.visibility = if (progress > 0.02f) View.VISIBLE else View.INVISIBLE

            fabPreviewGlow.alpha = progress
            fabPreviewGlow.scaleX = fabScale
            fabPreviewGlow.scaleY = fabScale
            fabPreviewGlow.visibility = if (progress > 0.02f) View.VISIBLE else View.INVISIBLE
        }

        ObjectAnimator.ofFloat(fabPreview, "translationY", 0f, -8f).apply {
            duration = 2200L
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        ObjectAnimator.ofFloat(fabPreviewGlow, "translationY", 0f, -8f).apply {
            duration = 2200L
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        ObjectAnimator.ofFloat(fabPreviewGlow, "rotation", 0f, 360f).apply {
            duration = 9000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }

        val btnSave = findViewById<Button>(R.id.btn_save)

        btnSave.setOnTouchListener { v, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80L).setInterpolator(AccelerateDecelerateInterpolator()).start()
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(120L).setInterpolator(OvershootInterpolator(1.2f)).start()
                }
            }
            false
        }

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

        fun bindPreview(container: FrameLayout, isOverlay: Boolean): ViewFlipper? {
            val layoutStyle = when (rgLayoutStyle.checkedRadioButtonId) {
                R.id.rb_layout_compact -> "compact"
                R.id.rb_layout_card -> "card"
                else -> "classic"
            }
            val layoutRes = when (layoutStyle) {
                "compact" -> R.layout.widget_dota_compact
                "card" -> R.layout.widget_dota_card
                else -> R.layout.widget_dota
            }

            container.removeAllViews()
            val inflatedView = layoutInflater.inflate(layoutRes, container, false)
            container.addView(inflatedView)

            val vfBottom = inflatedView.findViewById<ViewFlipper>(R.id.vf_bottom)
            if (vfBottom != null) {
                if (!isOverlay && layoutStyle == "classic" && cbHeroes.isChecked && cbFlip.isChecked) {
                    vfBottom.flipInterval = 3500
                    vfBottom.isAutoStart = true
                    vfBottom.startFlipping()
                } else {
                    vfBottom.stopFlipping()
                }
            }

            val cache = getSharedPreferences("dota_cache", Context.MODE_PRIVATE)
            val name = cache.getString("name", null) ?: prefs.getString("player_name", "AMANE MISA") ?: "AMANE MISA"
            val rank = cache.getString("rank", null) ?: prefs.getString("rank_text", "Legend [3]") ?: "Legend [3]"
            val stats = cache.getString("stats", "WR: 56.1%  •  101 W / 79 L")
            val recent = cache.getString("recent", "Last 20: —")

            inflatedView.findViewById<TextView>(R.id.tv_name)?.text = name
            inflatedView.findViewById<TextView>(R.id.tv_rank)?.text = rank
            inflatedView.findViewById<TextView>(R.id.tv_stats)?.text = stats
            inflatedView.findViewById<TextView>(R.id.tv_recent)?.text = recent

            val avatarFile = File(filesDir, "avatar.png")
            if (avatarFile.exists()) {
                BitmapFactory.decodeFile(avatarFile.absolutePath)?.let {
                    inflatedView.findViewById<ImageView>(R.id.iv_avatar)?.setImageBitmap(it)
                }
            }

            val medalFile = File(filesDir, "medal.png")
            if (medalFile.exists()) {
                BitmapFactory.decodeFile(medalFile.absolutePath)?.let {
                    inflatedView.findViewById<ImageView>(R.id.iv_medal)?.setImageBitmap(it)
                }
            }

            val starFile = File(filesDir, "star.png")
            val ivStar = inflatedView.findViewById<ImageView>(R.id.iv_star)
            if (ivStar != null) {
                if (starFile.exists() && cbMedal.isChecked) {
                    BitmapFactory.decodeFile(starFile.absolutePath)?.let {
                        ivStar.setImageBitmap(it)
                        ivStar.visibility = View.VISIBLE
                    }
                } else {
                    ivStar.visibility = View.GONE
                }
            }

            val formStyle = when (rgFormStyle.checkedRadioButtonId) {
                R.id.rb_form_dots -> "dots"
                R.id.rb_form_sparkline -> "sparkline"
                else -> "text"
            }

            val ivFormGraph = inflatedView.findViewById<ImageView>(R.id.iv_form_graph)
            if (ivFormGraph != null) {
                if (cbRecent.isChecked && formStyle != "text") {
                    val graphFile = File(filesDir, "form_graph.png")
                    if (graphFile.exists()) {
                        BitmapFactory.decodeFile(graphFile.absolutePath)?.let {
                            ivFormGraph.setImageBitmap(it)
                            ivFormGraph.visibility = View.VISIBLE
                        }
                    } else {
                        ivFormGraph.visibility = View.GONE
                    }
                } else {
                    ivFormGraph.visibility = View.GONE
                }
            }

            val hIds = intArrayOf(R.id.iv_hero1, R.id.iv_hero2, R.id.iv_hero3)
            val tIds = intArrayOf(R.id.tv_hero1, R.id.tv_hero2, R.id.tv_hero3)
            val hidsS = intArrayOf(R.id.iv_hero1_s, R.id.iv_hero2_s, R.id.iv_hero3_s)
            val tidsS = intArrayOf(R.id.tv_hero1_s, R.id.tv_hero2_s, R.id.tv_hero3_s)

            for (i in 0..2) {
                val heroFile = File(filesDir, "hero_$i.png")
                if (heroFile.exists()) {
                    BitmapFactory.decodeFile(heroFile.absolutePath)?.let { bmp ->
                        inflatedView.findViewById<ImageView>(hIds[i])?.setImageBitmap(bmp)
                        inflatedView.findViewById<ImageView>(hidsS[i])?.setImageBitmap(bmp)
                    }
                }
                val heroTxt = cache.getString("hero_txt_$i", "—")
                inflatedView.findViewById<TextView>(tIds[i])?.text = heroTxt
                inflatedView.findViewById<TextView>(tidsS[i])?.text = heroTxt
            }

            val alpha255 = (sbAlpha.progress * 255) / 100
            inflatedView.findViewById<ImageView>(R.id.iv_bg)?.imageAlpha = alpha255

            val accentColor = Color.parseColor(getSelectedColorHex())
            inflatedView.findViewById<TextView>(R.id.tv_rank)?.setTextColor(accentColor)

            inflatedView.findViewById<View>(R.id.iv_avatar)?.visibility = if (cbAvatar.isChecked) View.VISIBLE else View.GONE
            inflatedView.findViewById<View>(R.id.tv_name)?.visibility = if (cbName.isChecked) View.VISIBLE else View.GONE
            inflatedView.findViewById<View>(R.id.tv_rank)?.visibility = if (cbRank.isChecked) View.VISIBLE else View.GONE
            inflatedView.findViewById<View>(R.id.tv_stats)?.visibility = if (cbStats.isChecked) View.VISIBLE else View.GONE
            inflatedView.findViewById<View>(R.id.iv_medal)?.visibility = if (cbMedal.isChecked) View.VISIBLE else View.GONE
            inflatedView.findViewById<View>(R.id.tv_recent)?.visibility = if (cbRecent.isChecked) View.VISIBLE else View.GONE
            inflatedView.findViewById<View>(R.id.ll_heroes)?.visibility = if (cbHeroes.isChecked) View.VISIBLE else View.GONE

            if (layoutStyle == "classic") {
                val vfBottomView = inflatedView.findViewById<View>(R.id.vf_bottom)
                val llHeroesStatic = inflatedView.findViewById<View>(R.id.ll_heroes_static)
                if (!cbHeroes.isChecked) {
                    vfBottomView?.visibility = View.GONE
                    llHeroesStatic?.visibility = View.GONE
                } else if (cbFlip.isChecked) {
                    vfBottomView?.visibility = View.VISIBLE
                    llHeroesStatic?.visibility = View.GONE
                } else {
                    vfBottomView?.visibility = View.GONE
                    llHeroesStatic?.visibility = View.VISIBLE
                }
            }

            val (nameSp, rankSp, statsSp) = when (rgSize.checkedRadioButtonId) {
                R.id.rb_small -> Triple(9f, 15f, 9f)
                R.id.rb_large -> Triple(13f, 23f, 13f)
                else -> Triple(11f, 19f, 11f)
            }
            inflatedView.findViewById<TextView>(R.id.tv_name)?.textSize = nameSp
            inflatedView.findViewById<TextView>(R.id.tv_rank)?.textSize = rankSp
            inflatedView.findViewById<TextView>(R.id.tv_stats)?.textSize = statsSp

            return vfBottom
        }

        fun updateLivePreview() {
            currentVfBottom?.stopFlipping()
            currentVfBottom = bindPreview(previewContainer, false)
            if (previewOverlay.visibility == View.VISIBLE) {
                bindPreview(overlayPreviewContainer, true)
            }
        }

        updateLivePreview()

        fabPreview.setOnClickListener {
            bindPreview(overlayPreviewContainer, true)
            previewOverlay.alpha = 0f
            previewOverlay.scaleX = 0.9f
            previewOverlay.scaleY = 0.9f
            previewOverlay.visibility = View.VISIBLE
            previewOverlay.animate()
                .withLayer()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        previewOverlay.setOnClickListener {
            previewOverlay.animate()
                .withLayer()
                .alpha(0f)
                .scaleX(0.9f)
                .scaleY(0.9f)
                .setDuration(200)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    previewOverlay.visibility = View.GONE
                    previewOverlay.alpha = 1f
                    previewOverlay.scaleX = 1f
                    previewOverlay.scaleY = 1f
                }
                .start()
        }

        sbAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvAlphaLabel.text = "Непрозрачность фона: $progress%"
                updateLivePreview()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        rgLayoutStyle.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        rgColor.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        rgSize.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        rgFormStyle.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbAvatar.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbName.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbRank.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbStats.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbMedal.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbRecent.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbHeroes.setOnCheckedChangeListener { _, _ -> updateLivePreview() }
        cbFlip.setOnCheckedChangeListener { _, _ -> updateLivePreview() }

        val statsScroll = findViewById<ScrollView>(R.id.stats_scroll)
        val saveDockContainer = findViewById<View>(R.id.save_dock_container)

        val tabSettings = findViewById<TextView>(R.id.tab_settings)
        val tabStats = findViewById<TextView>(R.id.tab_stats)
        val tabSettingsStats = findViewById<TextView>(R.id.tab_settings_stats)
        val tabStatsStats = findViewById<TextView>(R.id.tab_stats_stats)

        var isStatsLoaded = false
        var currentMatchDetails: List<MatchDetail> = emptyList()
        var currentChartMode = StatsChartView.ChartType.LINE
        var currentMetric = "GPM"

        val btnGpm = findViewById<TextView>(R.id.btn_chart_gpm)
        val btnXpm = findViewById<TextView>(R.id.btn_chart_xpm)
        val btnKda = findViewById<TextView>(R.id.btn_chart_kda)
        val statsChartView = findViewById<StatsChartView>(R.id.stats_chart_view)
        val progressStats = findViewById<ProgressBar>(R.id.progress_stats)
        val btnStatsRefresh = findViewById<Button>(R.id.btn_stats_refresh)

        fun updateChartDisplay() {
            if (currentMatchDetails.isEmpty()) return
            val points = currentMatchDetails.map { match ->
                val value = when (currentMetric) {
                    "XPM" -> match.xpm
                    "KDA" -> match.kda
                    else -> match.gpm
                }
                MatchPoint(value, match.won)
            }
            statsChartView.setData(points, currentChartMode)
        }

        fun selectChartMetric(metric: String) {
            currentMetric = metric
            when (metric) {
                "GPM" -> {
                    currentChartMode = StatsChartView.ChartType.LINE
                    btnGpm.setBackgroundResource(R.drawable.bg_island_button)
                    btnGpm.setTextColor(Color.WHITE)
                    btnXpm.background = null
                    btnXpm.setBackgroundColor(Color.TRANSPARENT)
                    btnXpm.setTextColor(Color.parseColor("#FF8A94A6"))
                    btnKda.background = null
                    btnKda.setBackgroundColor(Color.TRANSPARENT)
                    btnKda.setTextColor(Color.parseColor("#FF8A94A6"))
                }
                "XPM" -> {
                    currentChartMode = StatsChartView.ChartType.LINE
                    btnXpm.setBackgroundResource(R.drawable.bg_island_button)
                    btnXpm.setTextColor(Color.WHITE)
                    btnGpm.background = null
                    btnGpm.setBackgroundColor(Color.TRANSPARENT)
                    btnGpm.setTextColor(Color.parseColor("#FF8A94A6"))
                    btnKda.background = null
                    btnKda.setBackgroundColor(Color.TRANSPARENT)
                    btnKda.setTextColor(Color.parseColor("#FF8A94A6"))
                }
                "KDA" -> {
                    currentChartMode = StatsChartView.ChartType.BAR
                    btnKda.setBackgroundResource(R.drawable.bg_island_button)
                    btnKda.setTextColor(Color.WHITE)
                    btnGpm.background = null
                    btnGpm.setBackgroundColor(Color.TRANSPARENT)
                    btnGpm.setTextColor(Color.parseColor("#FF8A94A6"))
                    btnXpm.background = null
                    btnXpm.setBackgroundColor(Color.TRANSPARENT)
                    btnXpm.setTextColor(Color.parseColor("#FF8A94A6"))
                }
            }
            updateChartDisplay()
        }

        btnGpm.setOnClickListener { selectChartMetric("GPM") }
        btnXpm.setOnClickListener { selectChartMetric("XPM") }
        btnKda.setOnClickListener { selectChartMetric("KDA") }

        fun switchToSettings() {
            mainScroll.visibility = View.VISIBLE
            saveDockContainer.visibility = View.VISIBLE
            statsScroll.visibility = View.GONE

            val triggerDistancePx = cardPreview.height.toFloat().takeIf { it > 0f } ?: (160f * resources.displayMetrics.density)
            val progress = (mainScroll.scrollY / triggerDistancePx).coerceIn(0f, 1f)
            val fabScale = 0.25f + 0.75f * progress

            fabPreview.alpha = progress
            fabPreview.scaleX = fabScale
            fabPreview.scaleY = fabScale
            fabPreview.isClickable = progress > 0.5f
            fabPreview.visibility = if (progress > 0.02f) View.VISIBLE else View.INVISIBLE

            fabPreviewGlow.alpha = progress
            fabPreviewGlow.scaleX = fabScale
            fabPreviewGlow.scaleY = fabScale
            fabPreviewGlow.visibility = if (progress > 0.02f) View.VISIBLE else View.INVISIBLE

            tabSettings.setBackgroundResource(R.drawable.bg_island_button)
            tabSettings.setTextColor(Color.WHITE)
            tabStats.background = null
            tabStats.setBackgroundColor(Color.TRANSPARENT)
            tabStats.setTextColor(Color.parseColor("#FF8A94A6"))

            tabSettingsStats.setBackgroundResource(R.drawable.bg_island_button)
            tabSettingsStats.setTextColor(Color.WHITE)
            tabStatsStats.background = null
            tabStatsStats.setBackgroundColor(Color.TRANSPARENT)
            tabStatsStats.setTextColor(Color.parseColor("#FF8A94A6"))
        }

        fun loadStatsData() {
            val accId = etAccountId.text.toString().trim().ifEmpty { "1209989684" }
            val statusTv = findViewById<TextView>(R.id.tv_stats_status)
            statusTv.text = "Загрузка статистики..."
            progressStats.visibility = View.VISIBLE
            btnStatsRefresh.isEnabled = false

            StatsRepository.fetchStats(this, accId) { summary, heroes, error ->
                progressStats.visibility = View.GONE
                btnStatsRefresh.isEnabled = true

                if (error != null) {
                    val errorMsg = if (error.contains("429")) {
                        "Слишком много запросов (429 Too Many Requests). Попробуйте позже."
                    } else {
                        "Ошибка: $error"
                    }
                    statusTv.text = errorMsg
                    Toast.makeText(this, errorMsg, Toast.LENGTH_SHORT).show()
                    return@fetchStats
                }

                if (summary == null || summary.matchDetails.isEmpty()) {
                    statusTv.text = "Список последних матчей пуст"
                    return@fetchStats
                }

                statusTv.text = "Данные успешно загружены"
                currentMatchDetails = summary.matchDetails
                updateChartDisplay()

                findViewById<TextView>(R.id.tv_stats_summary_main).text =
                    "WR: ${summary.winrate}  •  ${summary.wins} W / ${summary.losses} L"
                findViewById<TextView>(R.id.tv_stats_kda).text =
                    String.format("%.1f / %.1f / %.1f", summary.avgKills, summary.avgDeaths, summary.avgAssists)
                findViewById<TextView>(R.id.tv_stats_gpm_xpm).text =
                    "${summary.avgGpm} / ${summary.avgXpm}"

                if (heroes != null) {
                    val heroesContainer = findViewById<LinearLayout>(R.id.stats_heroes_container)
                    heroesContainer.removeAllViews()

                    val density = resources.displayMetrics.density

                    for (hero in heroes) {
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = android.view.Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply {
                                setMargins(0, (6 * density).toInt(), 0, (6 * density).toInt())
                            }
                        }

                        val iconIv = ImageView(this).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                (36 * density).toInt(),
                                (36 * density).toInt()
                            ).apply {
                                marginEnd = (12 * density).toInt()
                            }
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setBackgroundColor(Color.parseColor("#FF222E36"))
                        }
                        row.addView(iconIv)

                        if (hero.heroIconUrl.isNotEmpty()) {
                            thread {
                                try {
                                    val conn = URL(hero.heroIconUrl).openConnection() as HttpURLConnection
                                    conn.connectTimeout = 4000
                                    conn.readTimeout = 4000
                                    val bmp = BitmapFactory.decodeStream(conn.inputStream)
                                    if (bmp != null) {
                                        val rounded = roundCornersBmp(bmp, 10f * density)
                                        runOnUiThread { iconIv.setImageBitmap(rounded) }
                                    }
                                } catch (_: Exception) {}
                            }
                        }

                        val infoLayout = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                1f
                            )
                        }
                        val nameTv = TextView(this).apply {
                            text = hero.heroName
                            setTextColor(Color.parseColor("#FFF0F2F5"))
                            textSize = 13f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                        }
                        val gamesTv = TextView(this).apply {
                            text = "${hero.games} игр  •  ${hero.wins} побед"
                            setTextColor(Color.parseColor("#FF8A94A6"))
                            textSize = 11f
                        }
                        infoLayout.addView(nameTv)
                        infoLayout.addView(gamesTv)
                        row.addView(infoLayout)

                        val rightLayout = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = android.view.Gravity.END
                            layoutParams = LinearLayout.LayoutParams(
                                (110 * density).toInt(),
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                        }
                        val wrTv = TextView(this).apply {
                            text = String.format("%.1f%%", hero.winrate)
                            setTextColor(Color.parseColor("#FF2C936A"))
                            textSize = 13f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                        }
                        rightLayout.addView(wrTv)

                        val barContainer = FrameLayout(this).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                (6 * density).toInt()
                            ).apply {
                                topMargin = (4 * density).toInt()
                            }
                            background = android.graphics.drawable.GradientDrawable().apply {
                                setColor(Color.parseColor("#FF222E36"))
                                cornerRadius = 3f * density
                            }
                        }

                        val fillWidthPx = ((hero.winrate.coerceIn(0f, 100f) / 100f) * (110 * density)).toInt()
                        val fillView = View(this).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                fillWidthPx.coerceAtLeast(4),
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                            background = android.graphics.drawable.GradientDrawable().apply {
                                setColor(Color.parseColor("#FF2C936A"))
                                cornerRadius = 3f * density
                            }
                        }
                        barContainer.addView(fillView)
                        rightLayout.addView(barContainer)

                        row.addView(rightLayout)
                        heroesContainer.addView(row)
                    }
                }
                isStatsLoaded = true
            }
        }

        fun switchToStats() {
            mainScroll.visibility = View.GONE
            saveDockContainer.visibility = View.GONE
            fabPreview.visibility = View.GONE
            fabPreviewGlow.visibility = View.GONE
            statsScroll.visibility = View.VISIBLE

            tabSettings.background = null
            tabSettings.setBackgroundColor(Color.TRANSPARENT)
            tabSettings.setTextColor(Color.parseColor("#FF8A94A6"))
            tabStats.setBackgroundResource(R.drawable.bg_island_button)
            tabStats.setTextColor(Color.WHITE)

            tabSettingsStats.background = null
            tabSettingsStats.setBackgroundColor(Color.TRANSPARENT)
            tabSettingsStats.setTextColor(Color.parseColor("#FF8A94A6"))
            tabStatsStats.setBackgroundResource(R.drawable.bg_island_button)
            tabStatsStats.setTextColor(Color.WHITE)

            if (!isStatsLoaded) {
                loadStatsData()
            }
        }

        tabSettings.setOnClickListener { switchToSettings() }
        tabSettingsStats.setOnClickListener { switchToSettings() }
        tabStats.setOnClickListener { switchToStats() }
        tabStatsStats.setOnClickListener { switchToStats() }

        findViewById<Button>(R.id.btn_stats_refresh).setOnClickListener {
            loadStatsData()
        }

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

    private fun drawTrendSparkline(results: List<Boolean>, lineColor: Int): Bitmap {
        val width = 400
        val height = 60
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val ordered = results.reversed()
        if (ordered.isEmpty()) return bmp

        val points = ArrayList<Float>()
        var score = 0f
        var minScore = 0f
        var maxScore = 0f
        for (won in ordered) {
            score += if (won) 1f else -1f
            points.add(score)
            if (score < minScore) minScore = score
            if (score > maxScore) maxScore = score
        }

        val range = maxOf(maxScore - minScore, 1f)
        val pad = 10f
        val drawW = width - pad * 2
        val drawH = height - pad * 2

        if (points.size > 1) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lineColor
                strokeWidth = 4f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            for (i in 0 until points.size - 1) {
                val x1 = pad + (i.toFloat() / (points.size - 1)) * drawW
                val y1 = pad + drawH - ((points[i] - minScore) / range) * drawH
                val x2 = pad + ((i + 1).toFloat() / (points.size - 1)) * drawW
                val y2 = pad + drawH - ((points[i + 1] - minScore) / range) * drawH
                canvas.drawLine(x1, y1, x2, y2, paint)
            }
        }
        return bmp
    }

    private fun roundCornersBmp(bitmap: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()), radius, radius, paint)
        return out
    }

    override fun onDestroy() {
        super.onDestroy()
        currentVfBottom?.stopFlipping()
    }
}
