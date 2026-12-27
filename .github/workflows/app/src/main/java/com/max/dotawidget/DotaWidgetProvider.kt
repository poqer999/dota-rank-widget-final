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
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
// Аватарка со скруглёнными углами
                if (avatarUrl.isNotEmpty()) {
                    downloadBitmap(avatarUrl)?.let { raw ->
                        val rounded = roundCorners(raw, 22f)
                        saveBitmap(context, "avatar.png", rounded)
                        views.setImageViewBitmap(R.id.iv_avatar, rounded)
                    }
                }

                // Официальная медаль Dota 2 и звёзды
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
                        views.setImageViewBitmap(R.id.iv_star, bmp)
                    }
                } else {
                    File(context.filesDir, "star.png").delete()
                    views.setImageViewBitmap(R.id.iv_star, null)
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            } catch (_: Exception) {
                // Если нет сети, остаётся кэш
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
