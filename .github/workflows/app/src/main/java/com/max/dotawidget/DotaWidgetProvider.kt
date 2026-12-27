package com.max.dotawidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class DotaWidgetProvider : AppWidgetProvider() {

    private val accountId = "1209989684"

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
        // Тап по виджету принудительно обновляет данные
        val intent = Intent(context, DotaWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            val ids = appWidgetManager.getAppWidgetIds(
                ComponentName(context, DotaWidgetProvider::class.java)
            )
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val views = RemoteViews(context.packageName, R.layout.widget_dota)
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        // Сначала показываем кэш, чтобы не мигало пустотой
        val prefs = context.getSharedPreferences("dota_cache", Context.MODE_PRIVATE)
        views.setTextViewText(R.id.tv_name, prefs.getString("name", "AMANE MISA"))
        views.setTextViewText(R.id.tv_rank, prefs.getString("rank", "Обновление..."))
        views.setTextViewText(R.id.tv_stats, prefs.getString("stats", "WR: —"))
        appWidgetManager.updateAppWidget(widgetId, views)

        thread {
            try {
                val playerJson = getJson("https://api.opendota.com/api/players/$accountId")
                val wlJson = getJson("https://api.opendota.com/api/players/$accountId/wl")

                val name = playerJson.optJSONObject("profile")
                    ?.optString("personaname", "Player")
                    ?.uppercase() ?: "PLAYER"
                val rankTier = playerJson.optInt("rank_tier", 0)
                val leaderboard = playerJson.optInt("leaderboard_rank", 0)
                val rankText = parseRank(rankTier, leaderboard)

                val win = wlJson.optInt("win", 0)
                val lose = wlJson.optInt("lose", 0)
                val total = win + lose
                val wr = if (total > 0) String.format("%.1f%%", (win * 100.0) / total) else "—"
                val statsText = "WR: $wr  •  $win W / $lose L"

                prefs.edit()
                    .putString("name", name)
                    .putString("rank", rankText)
                    .putString("stats", statsText)
                    .apply()

                views.setTextViewText(R.id.tv_name, name)
                views.setTextViewText(R.id.tv_rank, rankText)
                views.setTextViewText(R.id.tv_stats, statsText)
                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (_: Exception) {
                // Если нет сети, остаётся кэш из SharedPreferences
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
