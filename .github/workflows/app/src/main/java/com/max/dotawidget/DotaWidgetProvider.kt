package com.max.dotawidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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
import android.graphics.Shader
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class DotaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        widgetId: Int
    ) {
        val settings = context.getSharedPreferences("dota_prefs", Context.MODE_PRIVATE)
        val accountId = settings.getString("account_id", "1209989684") ?: "1209989684"
        val bgAlphaPercent = settings.getInt("bg_alpha", 85)
        val accentColorHex = settings.getString("accent_color", "#FFE54D35") ?: "#FFE54D35"
        val tapAction = settings.getString("tap_action", "refresh") ?: "refresh"
        val showAvatar = settings.getBoolean("show_avatar", true)
        val showName = settings.getBoolean("show_name", true)
        val showRank = settings.getBoolean("show_rank", true)
        val showStats = settings.getBoolean("show_stats", true)
        val showMedal = settings.getBoolean("show_medal", true)
        val showRecent = settings.getBoolean("show_recent", true)
        val formStyle = settings.getString("form_style", "text") ?: "text"
        val showHeroes = settings.getBoolean("show_heroes", true)
        val enableFlip = settings.getBoolean("enable_flip", true)
        val enableShine = settings.getBoolean("enable_medal_shine", true)
        val enableWobble = settings.getBoolean("enable_medal_wobble", true)
        val sizePreset = settings.getString("size_preset", "medium") ?: "medium"

        val pendingIntent = if (tapAction == "settings") {
            val openSettings = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            PendingIntent.getActivity(
                context,
                widgetId + 100,
                openSettings,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val refreshIntent = Intent(context, DotaWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_IDS,
                    appWidgetManager.getAppWidgetIds(
                        ComponentName(context, DotaWidgetProvider::class.java)
                    )
                )
            }
            PendingIntent.getBroadcast(
                context,
                widgetId,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val layoutStyle = settings.getString("layout_style", "classic") ?: "classic"
        val layoutRes = when (layoutStyle) {
            "compact" -> R.layout.widget_dota_compact
            "card" -> R.layout.widget_dota_card
            else -> R.layout.widget_dota
        }
        val views = RemoteViews(context.packageName, layoutRes)
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        views.setOnClickPendingIntent(R.id.iv_bg, pendingIntent)
        views.setOnClickPendingIntent(R.id.ll_heroes, pendingIntent)

        val alpha255 = (bgAlphaPercent * 255) / 100
        views.setInt(R.id.iv_bg, "setImageAlpha", alpha255)
        views.setTextColor(R.id.tv_rank, Color.parseColor(accentColorHex))

        views.setViewVisibility(R.id.iv_avatar, if (showAvatar) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_name, if (showName) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_rank, if (showRank) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_stats, if (showStats) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.iv_medal, if (showMedal) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.iv_medal_shine, if (showMedal && enableShine) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_recent, if (showRecent) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.iv_form_graph, if (showRecent && formStyle != "text") View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.ll_heroes, if (showHeroes) View.VISIBLE else View.GONE)
        if (!enableWobble) {
            views.setBoolean(R.id.vf_medal, "setAutoStart", false)
        } else {
            views.setBoolean(R.id.vf_medal, "setAutoStart", true)
        }
        if (layoutStyle == "classic") {
            if (!showHeroes) {
                views.setViewVisibility(R.id.vf_bottom, View.GONE)
                views.setViewVisibility(R.id.ll_heroes_static, View.GONE)
            } else if (enableFlip) {
                views.setViewVisibility(R.id.vf_bottom, View.VISIBLE)
                views.setViewVisibility(R.id.ll_heroes_static, View.GONE)
            } else {
                views.setViewVisibility(R.id.vf_bottom, View.GONE)
                views.setViewVisibility(R.id.ll_heroes_static, View.VISIBLE)
            }
        }
        val (nameSp, rankSp, statsSp) = when (sizePreset) {
            "small" -> Triple(9f, 15f, 9f)
            "large" -> Triple(13f, 23f, 13f)
            else -> Triple(11f, 19f, 11f)
        }
        views.setTextViewTextSize(R.id.tv_name, TypedValue.COMPLEX_UNIT_SP, nameSp)
        views.setTextViewTextSize(R.id.tv_rank, TypedValue.COMPLEX_UNIT_SP, rankSp)
        views.setTextViewTextSize(R.id.tv_stats, TypedValue.COMPLEX_UNIT_SP, statsSp)

        // 0. Мгновенно показываем всё, что уже есть в кэше
        val cache = context.getSharedPreferences("dota_cache", Context.MODE_PRIVATE)
        views.setTextViewText(R.id.tv_name, cache.getString("name", "AMANE MISA"))
        views.setTextViewText(R.id.tv_rank, cache.getString("rank", "Обновление..."))
        views.setTextViewText(R.id.tv_stats, cache.getString("stats", "WR: —"))
        views.setTextViewText(R.id.tv_recent, cache.getString("recent", "Last 20: —"))
        if (showAvatar) loadCachedBitmap(context, "avatar.png")?.let { views.setImageViewBitmap(R.id.iv_avatar, it) }
        if (showMedal) {
            loadCachedBitmap(context, "medal.png")?.let {
                views.setImageViewBitmap(R.id.iv_medal, it)
                views.setImageViewBitmap(R.id.iv_medal_shine, drawMedalShine(it))
                views.setImageViewBitmap(R.id.iv_medal_p1, it)
                views.setImageViewBitmap(R.id.iv_medal_p2, it)
            }
            views.setViewVisibility(R.id.iv_medal_shine, if (enableShine) View.VISIBLE else View.GONE)
            val star = loadCachedBitmap(context, "star.png")
            views.setViewVisibility(R.id.iv_star, if (star != null) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.iv_star_shine, if (star != null && enableShine) View.VISIBLE else View.GONE)
            star?.let {
                views.setImageViewBitmap(R.id.iv_star, it)
                views.setImageViewBitmap(R.id.iv_star_shine, drawMedalShine(it))
                views.setImageViewBitmap(R.id.iv_star_p1, it)
                views.setImageViewBitmap(R.id.iv_star_p2, it)
            }
        } else {
            views.setViewVisibility(R.id.iv_star, View.GONE)
            views.setViewVisibility(R.id.iv_star_shine, View.GONE)
            views.setViewVisibility(R.id.iv_medal_shine, View.GONE)
        }
        if (showRecent && formStyle != "text") {
            loadCachedBitmap(context, "form_graph.png")?.let { views.setImageViewBitmap(R.id.iv_form_graph, it) }
        }
        loadCachedBitmap(context, "trend_big.png")?.let { views.setImageViewBitmap(R.id.iv_trend_big, it) }
        if (showHeroes) {
            val hIds = intArrayOf(R.id.iv_hero1, R.id.iv_hero2, R.id.iv_hero3)
            val tIds = intArrayOf(R.id.tv_hero1, R.id.tv_hero2, R.id.tv_hero3)
            val hidsS = intArrayOf(R.id.iv_hero1_s, R.id.iv_hero2_s, R.id.iv_hero3_s)
            val tidsS = intArrayOf(R.id.tv_hero1_s, R.id.tv_hero2_s, R.id.tv_hero3_s)
            for (i in 0..2) {
                loadCachedBitmap(context, "hero_$i.png")?.let { views.setImageViewBitmap(hIds[i], it) }
                views.setTextViewText(tIds[i], cache.getString("hero_txt_$i", "—"))
                loadCachedBitmap(context, "hero_$i.png")?.let { if (layoutStyle == "classic") views.setImageViewBitmap(hidsS[i], it) }
                if (layoutStyle == "classic") views.setTextViewText(tidsS[i], cache.getString("hero_txt_$i", "—"))
            }
        }
        appWidgetManager.updateAppWidget(widgetId, views)

        // Поэтапная загрузка в фоне
        thread {
            var avatarUrl = ""
            var rankTier = 0

            // ЭТАП 1: Профиль и общий W/L
            try {
                val playerJson = JSONObject(getText("https://api.opendota.com/api/players/$accountId"))
                val wlJson = JSONObject(getText("https://api.opendota.com/api/players/$accountId/wl"))

                val profile = playerJson.optJSONObject("profile")
                val name = profile?.optString("personaname", "Player")?.uppercase() ?: "PLAYER"
                avatarUrl = profile?.optString("avatarfull", "") ?: ""
                rankTier = playerJson.optInt("rank_tier", 0)
                val leaderboard = playerJson.optInt("leaderboard_rank", 0)
                val rankText = parseRank(rankTier, leaderboard)

                val win = wlJson.optInt("win", 0)
                val lose = wlJson.optInt("lose", 0)
                val total = win + lose
                val wr = if (total > 0) String.format("%.1f%%", (win * 100.0) / total) else "—"
                val statsText = "WR: $wr  •  $win W / $lose L"

                cache.edit()
                    .putString("name", name)
                    .putString("rank", rankText)
                    .putString("stats", statsText)
                    .apply()

                views.setTextViewText(R.id.tv_name, name)
                views.setTextViewText(R.id.tv_rank, rankText)
                views.setTextViewText(R.id.tv_stats, statsText)
                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (_: Exception) {}

            // ЭТАП 2: Аватарка, медаль и звёзды
            try {
                if (showAvatar && avatarUrl.isNotEmpty()) {
                    downloadBitmap(avatarUrl)?.let { raw ->
                        val rounded = roundCorners(raw, 20f)
                        saveBitmap(context, "avatar.png", rounded)
                        views.setImageViewBitmap(R.id.iv_avatar, rounded)
                    }
                }
                if (showMedal && rankTier > 0) {
                    val medal = rankTier / 10
                    val stars = rankTier % 10
                    if (medal in 1..8) {
                        downloadBitmap("https://www.opendota.com/assets/images/dota2/rank_icons/rank_icon_$medal.png")?.let { bmp ->
                            saveBitmap(context, "medal.png", bmp)
                            views.setImageViewBitmap(R.id.iv_medal, bmp)
                            views.setImageViewBitmap(R.id.iv_medal_shine, drawMedalShine(bmp))
                            views.setImageViewBitmap(R.id.iv_medal_p1, bmp)
                            views.setImageViewBitmap(R.id.iv_medal_p2, bmp)
                            views.setViewVisibility(R.id.iv_medal_shine, if (enableShine) View.VISIBLE else View.GONE)
                            if (enableShine) {
                                views.setImageViewBitmap(R.id.iv_medal_shine, drawMedalShine(bmp))
                            }
                        }
                    }
                    if (medal in 1..7 && stars in 1..5) {
                        downloadBitmap("https://www.opendota.com/assets/images/dota2/rank_icons/rank_star_$stars.png")?.let { bmp ->
                            saveBitmap(context, "star.png", bmp)
                            views.setViewVisibility(R.id.iv_star, View.VISIBLE)
                            views.setImageViewBitmap(R.id.iv_star, bmp)
                            views.setViewVisibility(R.id.iv_star_shine, if (enableShine) View.VISIBLE else View.GONE)
                            if (enableShine) {
                                views.setImageViewBitmap(R.id.iv_star_shine, drawMedalShine(bmp))
                            }
                            views.setImageViewBitmap(R.id.iv_star_p1, bmp)
                            views.setImageViewBitmap(R.id.iv_star_p2, bmp)
                        }
                    } else {
                        File(context.filesDir, "star.png").delete()
                        views.setViewVisibility(R.id.iv_star, View.GONE)
                        views.setViewVisibility(R.id.iv_star_shine, View.GONE)
                    }
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (_: Exception) {}

            // ЭТАП 3: Форма за 20 игр + стрик + точки/график
            if (showRecent) {
                try {
                    val recentArr = JSONArray(getText("https://api.opendota.com/api/players/$accountId/recentMatches"))
                    var rWin = 0
                    var rLose = 0
                    var streak = 0
                    var streakType = ""
                    var streakActive = true
                    val results = ArrayList<Boolean>()

                    val count = minOf(20, recentArr.length())
                    for (i in 0 until count) {
                        val m = recentArr.getJSONObject(i)
                        val playerSlot = m.optInt("player_slot", 0)
                        val radiantWin = m.optBoolean("radiant_win", false)
                        val isRadiant = playerSlot < 128
                        val won = (isRadiant && radiantWin) || (!isRadiant && !radiantWin)
                        results.add(won)
                        if (won) rWin++ else rLose++

                        if (streakActive) {
                            val current = if (won) "W" else "L"
                            if (i == 0) {
                                streakType = current
                                streak = 1
                            } else if (current == streakType) {
                                streak++
                            } else {
                                streakActive = false
                            }
                        }
                    }
                    val recentText = "Last $count: ${rWin}W-${rLose}L  •  Streak: $streak$streakType"
                    cache.edit().putString("recent", recentText).apply()
                    views.setTextViewText(R.id.tv_recent, recentText)

                    if (formStyle == "dots") {
                        val bmp = drawFormDots(results)
                        saveBitmap(context, "form_graph.png", bmp)
                        views.setViewVisibility(R.id.iv_form_graph, View.VISIBLE)
                        views.setImageViewBitmap(R.id.iv_form_graph, bmp)
                    } else if (formStyle == "sparkline") {
                        val bmp = drawSparkline(results, Color.parseColor(accentColorHex))
                        saveBitmap(context, "form_graph.png", bmp)
                        views.setViewVisibility(R.id.iv_form_graph, View.VISIBLE)
                        views.setImageViewBitmap(R.id.iv_form_graph, bmp)
                    } else {
                        views.setViewVisibility(R.id.iv_form_graph, View.GONE)
                    }
                    val bigTrend = drawSparkline(results, Color.parseColor("#FF4CAF50"))
                    saveBitmap(context, "trend_big.png", bigTrend)
                    views.setImageViewBitmap(R.id.iv_trend_big, bigTrend)

                    appWidgetManager.updateAppWidget(widgetId, views)
                } catch (_: Exception) {}
            }

            // ЭТАП 4: Топ-3 героев (словарь героев кэшируем навсегда)
            if (showHeroes) {
                try {
                    val heroesArr = JSONArray(getText("https://api.opendota.com/api/players/$accountId/heroes"))

                    var heroMapRaw = cache.getString("hero_map_json", null)
                    if (heroMapRaw.isNullOrEmpty()) {
                        val constJson = JSONObject(getText("https://api.opendota.com/api/constants/heroes"))
                        val compactMap = JSONObject()
                        val keys = constJson.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val hObj = constJson.getJSONObject(key)
                            val hId = hObj.optInt("id", -1)
                            val imgPath = hObj.optString("img", "")
                            if (hId > 0 && imgPath.isNotEmpty()) {
                                compactMap.put(hId.toString(), "https://cdn.cloudflare.steamstatic.com$imgPath")
                            }
                        }
                        heroMapRaw = compactMap.toString()
                        cache.edit().putString("hero_map_json", heroMapRaw).apply()
                    }
                    val idToImg = JSONObject(heroMapRaw)

                    val hIds = intArrayOf(R.id.iv_hero1, R.id.iv_hero2, R.id.iv_hero3)
                    val tIds = intArrayOf(R.id.tv_hero1, R.id.tv_hero2, R.id.tv_hero3)
                    val editor = cache.edit()
                    val hidsS = intArrayOf(R.id.iv_hero1_s, R.id.iv_hero2_s, R.id.iv_hero3_s)
                    val tidsS = intArrayOf(R.id.tv_hero1_s, R.id.tv_hero2_s, R.id.tv_hero3_s)

                    for (i in 0 until minOf(3, heroesArr.length())) {
                        val h = heroesArr.getJSONObject(i)
                        val hId = h.optInt("hero_id", 0)
                        val games = h.optInt("games", 0)
                        val wins = h.optInt("win", 0)
                        val hWr = if (games > 0) (wins * 100) / games else 0
                        val txt = "$hWr% • ${games}g"
                        editor.putString("hero_txt_$i", txt)
                        views.setTextViewText(tIds[i], txt)
                        if (layoutStyle == "classic") {
                            views.setTextViewText(tidsS[i], txt)
                        }

                        val imgUrl = idToImg.optString(hId.toString(), "")
                        if (imgUrl.isNotEmpty()) {
                            downloadBitmap(imgUrl)?.let { raw ->
                                val rounded = roundCorners(raw, 12f)
                                saveBitmap(context, "hero_$i.png", rounded)
                                views.setImageViewBitmap(hIds[i], rounded)
                                if (layoutStyle == "classic") {
                                    views.setImageViewBitmap(hidsS[i], rounded)
                                }
                            }
                        }
                    }
                    editor.apply()
                    appWidgetManager.updateAppWidget(widgetId, views)
                } catch (_: Exception) {}
            }
        }
    }

    private fun drawFormDots(results: List<Boolean>): Bitmap {
        val width = 320
        val height = 36
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val ordered = results.reversed()
        val n = ordered.size
        if (n == 0) return bmp

        val gap = 4f
        val radius = minOf(((width - gap * (n - 1)) / n) / 2f, 6.5f)
        val step = radius * 2f + gap
        val cy = height / 2f

        for (i in 0 until n) {
            paint.color = if (ordered[i]) Color.parseColor("#FF4CAF50") else Color.parseColor("#FFE54D35")
            val cx = radius + i * step
            canvas.drawCircle(cx, cy, radius, paint)
        }
        return bmp
    }

    private fun drawSparkline(results: List<Boolean>, lineColor: Int): Bitmap {
        val width = 320
        val height = 36
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val ordered = results.reversed()
        if (ordered.size < 2) return bmp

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
        val pad = 6f
        val drawW = width - pad * 2
        val drawH = height - pad * 2

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            strokeWidth = 3.5f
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
        return bmp
    }

    private fun getText(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        return try {
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun roundCorners(bitmap: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()), radius, radius, paint)
        return out
    }

    private fun saveBitmap(context: Context, fileName: String, bitmap: Bitmap) {
        try {
            FileOutputStream(File(context.filesDir, fileName)).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, it)
            }
        } catch (_: Exception) {}
    }

    private fun loadCachedBitmap(context: Context, fileName: String): Bitmap? {
        val file = File(context.filesDir, fileName)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    private fun parseRank(tier: Int, leaderboard: Int): String {
        if (leaderboard > 0) return "Immortal #$leaderboard"
        if (tier == 0) return "Unranked"
        val medal = tier / 10
        val stars = tier % 10
        val name = when (medal) {
            1 -> "Herald"
            2 -> "Guardian"
            3 -> "Crusader"
            4 -> "Archon"
            5 -> "Legend"
            6 -> "Ancient"
            7 -> "Divine"
            8 -> "Immortal"
            else -> "Unranked"
        }
        return if (medal == 8 || stars == 0) name else "$name [$stars]"
    }   
    private fun drawMedalShine(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(src, 0f, 0f, null)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shader = android.graphics.LinearGradient(
            src.width * 0.15f, 0f,
            src.width * 0.85f, src.height.toFloat(),
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(140, 255, 255, 255),
                Color.argb(230, 255, 255, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.40f, 0.48f, 0.52f, 0.60f),
            android.graphics.Shader.TileMode.CLAMP
        )
        paint.shader = shader
        // Режим SRC_ATOP рисует блик строго поверх непрозрачных пикселей медали
        paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP)
        canvas.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), paint)
        return out
    }
}
