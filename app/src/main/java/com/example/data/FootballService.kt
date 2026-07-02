package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object FootballService {
    private const val TAG = "FootballService"
    private const val API_KEY = "63dca76623214d88bfa3369641de91e1"
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val CACHE_EXPIRY_MS = 5 * 60 * 1000L // 5 minutes cache expiry

    suspend fun fetchMatches(context: Context, apiKey: String, forceRefresh: Boolean = false): List<FootballMatch> = withContext(Dispatchers.IO) {
        val cachePrefs = context.getSharedPreferences("football_cache_prefs", Context.MODE_PRIVATE)
        val cacheKey = "matches_cache"
        val cacheTimeKey = "matches_cache_time"

        val cachedJson = cachePrefs.getString(cacheKey, null)
        val cachedTime = cachePrefs.getLong(cacheTimeKey, 0L)
        val now = System.currentTimeMillis()

        if (!forceRefresh && cachedJson != null && (now - cachedTime < CACHE_EXPIRY_MS)) {
            Log.d(TAG, "Returning cached football matches")
            try {
                return@withContext parseMatchesJson(cachedJson)
            } catch (e: Exception) {
                Log.e(TAG, "Error parsing cached football matches: ${e.message}", e)
            }
        }

        val url = "https://api.football-data.org/v4/matches"
        Log.d(TAG, "Fetching football matches from API: $url")

        try {
            val request = Request.Builder()
                .url(url)
                .header("X-Auth-Token", apiKey)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception("API call failed with code: ${response.code}")
                }

                val bodyString = response.body?.string() ?: throw Exception("Response body is empty")
                
                // Save to Cache
                cachePrefs.edit()
                    .putString(cacheKey, bodyString)
                    .putLong(cacheTimeKey, now)
                    .apply()

                return@withContext parseMatchesJson(bodyString)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching football matches from API: ${e.message}", e)
            // Fallback to expired cache if available
            if (cachedJson != null) {
                Log.d(TAG, "Returning expired cache as fallback due to error: ${e.message}")
                try {
                    return@withContext parseMatchesJson(cachedJson)
                } catch (pe: Exception) {
                    Log.e(TAG, "Error parsing fallback cached matches: ${pe.message}", pe)
                }
            }
            throw e
        }
    }

    private fun parseMatchesJson(jsonString: String): List<FootballMatch> {
        val matches = mutableListOf<FootballMatch>()
        val jsonObj = JSONObject(jsonString)
        val matchesArray = jsonObj.optJSONArray("matches") ?: return emptyList()

        for (i in 0 until matchesArray.length()) {
            val matchObj = matchesArray.getJSONObject(i)
            val id = matchObj.optInt("id", 0)
            val utcDate = matchObj.optString("utcDate", "")
            val status = matchObj.optString("status", "")
            val matchday = if (matchObj.has("matchday") && !matchObj.isNull("matchday")) matchObj.optInt("matchday") else null
            val stage = matchObj.optString("stage", "")

            // Home Team
            val homeObj = matchObj.getJSONObject("homeTeam")
            val homeTeam = TeamInfo(
                id = homeObj.optInt("id", 0),
                name = homeObj.optString("name", ""),
                shortName = homeObj.optString("shortName", ""),
                tla = homeObj.optString("tla", ""),
                crest = homeObj.optString("crest", "")
            )

            // Away Team
            val awayObj = matchObj.getJSONObject("awayTeam")
            val awayTeam = TeamInfo(
                id = awayObj.optInt("id", 0),
                name = awayObj.optString("name", ""),
                shortName = awayObj.optString("shortName", ""),
                tla = awayObj.optString("tla", ""),
                crest = awayObj.optString("crest", "")
            )

            // Score
            val scoreObj = matchObj.getJSONObject("score")
            val winner = scoreObj.optString("winner", "")
            val duration = scoreObj.optString("duration", "")
            
            val fullTimeObj = scoreObj.optJSONObject("fullTime")
            val fullTime = if (fullTimeObj != null) {
                val homeScore = if (fullTimeObj.isNull("home")) null else fullTimeObj.optInt("home")
                val awayScore = if (fullTimeObj.isNull("away")) null else fullTimeObj.optInt("away")
                TeamScore(homeScore, awayScore)
            } else {
                TeamScore(null, null)
            }

            val halfTimeObj = scoreObj.optJSONObject("halfTime")
            val halfTime = if (halfTimeObj != null) {
                val homeScore = if (halfTimeObj.isNull("home")) null else halfTimeObj.optInt("home")
                val awayScore = if (halfTimeObj.isNull("away")) null else halfTimeObj.optInt("away")
                TeamScore(homeScore, awayScore)
            } else {
                null
            }

            val score = MatchScore(winner, duration, fullTime, halfTime)

            // Competition
            val compObj = matchObj.getJSONObject("competition")
            val competition = CompetitionInfo(
                id = compObj.optInt("id", 0),
                name = compObj.optString("name", ""),
                code = compObj.optString("code", ""),
                type = compObj.optString("type", ""),
                emblem = compObj.optString("emblem", "")
            )

            matches.add(
                FootballMatch(
                    id = id,
                    utcDate = utcDate,
                    status = status,
                    matchday = matchday,
                    stage = stage,
                    homeTeam = homeTeam,
                    awayTeam = awayTeam,
                    score = score,
                    competition = competition
                )
            )
        }
        return matches
    }
}
