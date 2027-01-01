package com.max.dotawidget

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

data class MatchDetail(
    val gpm: Float,
    val xpm: Float,
    val kda: Float,
    val won: Boolean
)

data class SummaryData(
    val winrate: String,
    val wins: Int,
    val losses: Int,
    val avgKills: Float,
    val avgDeaths: Float,
    val avgAssists: Float,
    val avgGpm: Int,
    val avgXpm: Int,
    val matchesResults: List<Boolean>,
    val matchDetails: List<MatchDetail>
)

data class HeroStat(
    val heroId: Int,
    val heroName: String,
    val heroIconUrl: String,
    val games: Int,
    val wins: Int,
    val winrate: Float
)

object StatsRepository {

    fun fetchStats(
        context: Context,
        accountId: String,
        callback: (SummaryData?, List<HeroStat>?, String?) -> Unit
    ) {
        thread {
            try {
                // 1. Fetch recent matches
                val recentUrl = "https://api.opendota.com/api/players/$accountId/recentMatches"
                val recentJsonStr = getHttpText(recentUrl)
                val recentArr = JSONArray(recentJsonStr)

                if (recentArr.length() == 0) {
                    Handler(Looper.getMainLooper()).post {
                        callback(null, null, "Список последних игр пуст")
                    }
                    return@thread
                }

                var wins = 0
                var losses = 0
                var totalKills = 0
                var totalDeaths = 0
                var totalAssists = 0
                var totalGpm = 0
                var totalXpm = 0
                val results = ArrayList<Boolean>()
                val matchDetails = ArrayList<MatchDetail>()

                val count = minOf(20, recentArr.length())
                for (i in 0 until count) {
                    val m = recentArr.getJSONObject(i)
                    val playerSlot = m.optInt("player_slot", 0)
                    val radiantWin = m.optBoolean("radiant_win", false)
                    val isRadiant = playerSlot < 128
                    val won = (isRadiant && radiantWin) || (!isRadiant && !radiantWin)
                    results.add(won)
                    if (won) wins++ else losses++

                    val k = m.optInt("kills", 0)
                    val d = m.optInt("deaths", 0)
                    val a = m.optInt("assists", 0)
                    val gpm = m.optInt("gold_per_min", 0).toFloat()
                    val xpm = m.optInt("xp_per_min", 0).toFloat()
                    val kda = (k + a).toFloat() / maxOf(1, d).toFloat()

                    totalKills += k
                    totalDeaths += d
                    totalAssists += a
                    totalGpm += gpm.toInt()
                    totalXpm += xpm.toInt()

                    matchDetails.add(MatchDetail(gpm, xpm, kda, won))
                }

                val totalGames = wins + losses
                val wr = if (totalGames > 0) String.format("%.1f%%", (wins * 100.0) / totalGames) else "0.0%"
                val avgK = if (count > 0) totalKills.toFloat() / count else 0f
                val avgD = if (count > 0) totalDeaths.toFloat() / count else 0f
                val avgA = if (count > 0) totalAssists.toFloat() / count else 0f
                val avgG = if (count > 0) totalGpm / count else 0
                val avgX = if (count > 0) totalXpm / count else 0

                val summary = SummaryData(wr, wins, losses, avgK, avgD, avgA, avgG, avgX, results, matchDetails)

                // 2. Fetch heroes stats & hero constants
                val heroesUrl = "https://api.opendota.com/api/players/$accountId/heroes"
                val heroesArr = JSONArray(getHttpText(heroesUrl))

                val cache = context.getSharedPreferences("dota_stats_cache", Context.MODE_PRIVATE)
                var heroMapRaw = cache.getString("hero_map_json", null)
                if (heroMapRaw.isNullOrEmpty()) {
                    try {
                        val constJson = JSONObject(getHttpText("https://api.opendota.com/api/constants/heroes"))
                        val compactMap = JSONObject()
                        val keys = constJson.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val hObj = constJson.getJSONObject(key)
                            val hId = hObj.optInt("id", -1)
                            val imgPath = hObj.optString("img", "")
                            val name = hObj.optString("localized_name", "Hero")
                            if (hId > 0) {
                                val heroInfo = JSONObject()
                                heroInfo.put("name", name)
                                heroInfo.put("img", "https://cdn.cloudflare.steamstatic.com$imgPath")
                                compactMap.put(hId.toString(), heroInfo)
                            }
                        }
                        heroMapRaw = compactMap.toString()
                        cache.edit().putString("hero_map_json", heroMapRaw).apply()
                    } catch (_: Exception) {}
                }

                val heroMap = if (!heroMapRaw.isNullOrEmpty()) JSONObject(heroMapRaw) else JSONObject()
                val heroStatsList = ArrayList<HeroStat>()

                for (i in 0 until heroesArr.length()) {
                    val h = heroesArr.getJSONObject(i)
                    val hId = h.optInt("hero_id", 0)
                    val games = h.optInt("games", 0)
                    val hWins = h.optInt("win", 0)
                    val wrVal = if (games > 0) (hWins * 100f) / games else 0f

                    val info = heroMap.optJSONObject(hId.toString())
                    val hName = info?.optString("name", "Hero $hId") ?: "Hero $hId"
                    val hImg = info?.optString("img", "") ?: ""

                    heroStatsList.add(HeroStat(hId, hName, hImg, games, hWins, wrVal))
                }

                heroStatsList.sortWith(compareByDescending { it.games })
                val topHeroes = heroStatsList.take(10)

                Handler(Looper.getMainLooper()).post {
                    callback(summary, topHeroes, null)
                }
            } catch (e: Exception) {
                val msg = if (e.message?.contains("429") == true || e.toString().contains("429")) {
                    "Слишком много запросов (429 Too Many Requests). Попробуйте позже."
                } else {
                    e.localizedMessage ?: "Ошибка загрузки статистики"
                }
                Handler(Looper.getMainLooper()).post {
                    callback(null, null, msg)
                }
            }
        }
    }

    private fun getHttpText(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        val code = conn.responseCode
        if (code == 429) {
            throw Exception("429 Too Many Requests")
        }
        if (code != 200) {
            throw Exception("HTTP Error: $code")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }
}
