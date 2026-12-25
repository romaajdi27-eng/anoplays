
package com.openwave.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val artwork: String,
    val duration: Int,
    val streamUrl: String
)

object AudiusApi {

    private const val BASE =
        "https://discoveryprovider.audius.co/v1"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun trending(): List<Track> =
        request("$BASE/tracks/trending?limit=30")

    suspend fun search(query: String): List<Track> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return request(
            "$BASE/tracks/search?query=$encoded&limit=30&sort_method=popular"
        )
    }

    private suspend fun request(url: String): List<Track> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception("Audius HTTP ${response.code}")
                }

                val json = JSONObject(
                    response.body?.string()
                        ?: throw Exception("Пустой ответ Audius")
                )

                val data = json.optJSONArray("data")
                    ?: return@withContext emptyList()

                buildList {
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue
                        val id = item.optString("id")
                        if (id.isBlank()) continue

                        val user = item.optJSONObject("user")
                        val artworkObject =
                            item.optJSONObject("artwork")

                        val artwork =
                            artworkObject?.optString("480x480")
                                ?.takeIf { !it.isNullOrBlank() }
                                ?: artworkObject?.optString("150x150")
                                    ?.takeIf { !it.isNullOrBlank() }
                                ?: ""

                        add(
                            Track(
                                id = id,
                                title = item.optString(
                                    "title",
                                    "Без названия"
                                ),
                                artist = user?.optString(
                                    "name",
                                    "Audius"
                                ) ?: "Audius",
                                artwork = artwork,
                                duration = item.optInt("duration", 0),
                                streamUrl =
                                    "$BASE/tracks/$id/stream"
                            )
                        )
                    }
                }
            }
        }
}
