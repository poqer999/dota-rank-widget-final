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
        val sizePreset = settings.getString("size_preset", "medium") ?: "medium"

        val pendingIntent = if (tapAction == "settings") {
            val openSettings = Intent(context, MainActivity::class.java)
            PendingIntent.getActivity(
                context, 1, openSettings,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val refreshIntent = Intent(context, DotaWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                val ids = appWidgetManager.getAppWidgetIds(
                    ComponentName(context, DotaWidgetProvider::class.java)
                )
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            PendingIntent.getBroadcast(
                context, 0, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val views = RemoteViews(context.packageName, R.layout.widget_dota)
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        // Применяем прозрачность фона
        val alpha255 = (bgAlphaPercent * 255) / 100
        views.setInt(R.id.widget_root, "setBackgroundColor", Color.argb(alpha255, 18, 21, 28))

        // Применяем цвет ранга
        views.setTextColor(R.id.tv_rank, Color.parseColor(accentColorHex))

        // Видимость блоков
        views.setViewVisibility(R.id.iv_avatar, if (showAvatar) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_name, if (showName) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_rank, if (showRank) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.tv_stats, if (showStats) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.iv_medal, if (showMedal) View.VISIBLE else View.GONE)
        // Размер шрифтов
        val (nameSp, rankSp, statsSp) = when (sizePreset) {
            "small" -> Triple(9f, 15f, 9f)
            "large" -> Triple(13f, 23f, 13f)
            else -> Triple(11f, 19f, 11f)
        }
        views.setTextViewTextSize(R.id.tv_name, TypedValue.COMPLEX_UNIT_SP, nameSp)
        views.setTextViewTextSize(R.id.tv_rank, TypedValue.COMPLEX_UNIT_SP, rankSp)
        views.setTextViewTextSize(R.id.tv_stats, TypedValue.COMPLEX_UNIT_SP, statsSp)

        // Кэш
        val cache = context.getSharedPreferences("dota_cache", Context.MODE_PRIVATE)
        views.setTextViewText(R.id.tv_name, cache.getString("name", "AMANE MISA"))
        views.setTextViewText(R.id.tv_rank, cache.getString("rank", "Обновление..."))
        views.setTextViewText(R.id.tv_stats, cache.getString("stats", "WR: —"))
        if (showAvatar) {
            loadCachedBitmap(context, "avatar.png")?.let { views.setImageViewBitmap(R.id.iv_avatar, it) }
        }
        if (showMedal) {
            loadCachedBitmap(context, "medal.png")?.let { views.setImageViewBitmap(R.id.iv_medal, it) }
            val cachedStar = loadCachedBitmap(context, "star.png")
            if (cachedStar != null) {
                views.setViewVisibility(R.id.iv_star, View.VISIBLE)
                views.setImageViewBitmap(R.id.iv_star, cachedStar)
            } else {
                views.setViewVisibility(R.id.iv_star, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.iv_star, View.GONE)
        }

        appWidgetManager.updateAppWidget(widgetId, views)

        thread {
            try {
                val playerJson = getJson("https://api.opendota.com/api/players/$accountId")
                val wlJson = getJson("https://api.opendota.com/api/players/$accountId/wl")

                val profile = playerJson.optJSONObject("profile")
                val name = profile?.optString("personaname", "Player")?.uppercase() ?: "PLAYER"
                val avatarUrl = profile?.optString("avatarfull", "") ?: ""
                val rankTier = playerJson.optInt("rank_tier", 0)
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

                if (showAvatar && avatarUrl.isNotEmpty()) {
                    downloadBitmap(avatarUrl)?.let { raw ->
                        val rounded = roundCorners(raw, 22f)
                        saveBitmap(context, "avatar.png", rounded)
                        views.setImageViewBitmap(R.id.iv_avatar, rounded)
                    }
                }

                if (showMedal) {
                    val medal = rankTier / 10
                    val stars = rankTier % 10
                    if (medal in 1..8) {
                        val medalUrl = "https://www.opendota.com/assets/images/dota2/rank_icons/rank_icon_$medal.png"
                        downloadBitmap(medalUrl)?.let { bmp ->
                            saveBitmap(context, "medal.png", bmp)
                            views.setImageViewBitmap(R.id.iv_medal, bmp)
                        }
    }
                    if (medal in 1..7 && stars in 1..5) {
                        val starUrl = "https://www.opendota.com/assets/images/dota2/rank_icons/rank_star_$stars.png"
                        downloadBitmap(starUrl)?.let { bmp ->
                            saveBitmap(context, "star.png", bmp)
                            views.setViewVisibility(R.id.iv_star, View.VISIBLE)
                            views.setImageViewBitmap(R.id.iv_star, bmp)
                        }
                    } else {
                        File(context.filesDir, "star.png").delete()
                        views.setViewVisibility(R.id.iv_star, View.GONE)
                    }
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (_: Exception) {
            }
        }
    }

    private fun getJson(urlStr: String): JSONObject {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        return JSONObject(text)
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        return try {
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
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
}
