package com.openwave.app

import kotlinx.coroutines.launch
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Track(
    val title: String,
    val artist: String,
    val url: String
)

class MainActivity : ComponentActivity() {
    private val client = OkHttpClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val player = ExoPlayer.Builder(this).build()

        setContent {
            OpenWaveApp(
                onPlay = { track ->
                    player.setMediaItem(MediaItem.fromUri(track.url))
                    player.prepare()
                    player.play()
                }
            )
        }
    }
}

@Composable
fun OpenWaveApp(onPlay: (Track) -> Unit) {
    var query by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(setOf<String>()) }

    val scope = rememberCoroutineScope()

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Color.Black,
            surface = Color(0xFF151515),
            primary = Color.White
        )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(20.dp)
        ) {
            Text(
                "OpenWave",
                color = Color.White,
                fontSize = 30.sp
            )

            Spacer(Modifier.height(18.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Поиск музыки") },
                singleLine = true
            )

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = {
                    loading = true
                    error = ""
                    tracks = emptyList()

                    scope.launch {
                        try {
                            tracks = searchTracks(query)
                            if (tracks.isEmpty()) {
                                error = "Ничего не найдено"
                            }
                        } catch (e: Exception) {
                            error = "Ошибка поиска: ${e.message}"
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Найти")
            }

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            if (error.isNotBlank()) {
                Text(error, color = Color.Red)
            }

            LazyColumn {
                items(tracks) { track ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPlay(track) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = Color.White)
                            Text(track.artist, color = Color.Gray)
                        }

                        Text(
                            if (track.title in favorites) "?" else "?",
                            color = Color.White,
                            modifier = Modifier.clickable {
                                favorites =
                                    if (track.title in favorites)
                                        favorites - track.title
                                    else favorites + track.title
                            }
                        )
                    }

                    HorizontalDivider(color = Color.DarkGray)
                }
            }
        }
    }
}

suspend fun searchTracks(query: String): List<Track> =
    withContext(Dispatchers.IO) {
        val client = OkHttpClient()
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val result = mutableListOf<Track>()

        // Audius
        try {
            val request = Request.Builder()
                .url("https://discoveryprovider.audius.co/v1/tracks/search?query=$encoded&limit=20")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body!!.string())
                    val data = json.getJSONArray("data")

                    for (i in 0 until data.length()) {
                        val item = data.getJSONObject(i)
                        val id = item.getString("id")
                        val title = item.optString("title", "Без названия")
                        val artist = item.optJSONObject("user")
                            ?.optString("name", "Audius") ?: "Audius"

                        result.add(
                            Track(
                                title,
                                artist,
                                "https://discoveryprovider.audius.co/v1/tracks/$id/stream"
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        // Internet Archive
        try {
            val request = Request.Builder()
                .url("https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&rows=10&page=1&output=json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body!!.string())
                    val docs = json.getJSONObject("response")
                        .getJSONArray("docs")

                    for (i in 0 until docs.length()) {
                        val item = docs.getJSONObject(i)
                        val id = item.optString("identifier")
                        if (id.isBlank()) continue

                        result.add(
                            Track(
                                item.optString("title", id),
                                "Internet Archive",
                                "https://archive.org/download/$id"
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        result
    }
