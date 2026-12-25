
package com.openwave.app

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class Track(
    val title: String,
    val artist: String,
    val url: String
)

class MainActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        setContent {
            OpenWaveApp(
                onPlay = { track ->
                    player.setMediaItem(
                        MediaItem.fromUri(track.url)
                    )
                    player.prepare()
                    player.play()
                }
            )
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
fun OpenWaveApp(
    onPlay: (Track) -> Unit
) {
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
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(20.dp)
        ) {

            Text(
                text = "OpenWave",
                color = Color.White,
                fontSize = 30.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Поиск музыки")
                },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    if (query.isBlank()) {
                        error = "Введите название песни"
                    } else {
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
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading
            ) {
                Text("Найти")
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    ),
                    color = Color.White
                )
            }

            if (error.isNotBlank()) {
                Text(
                    text = error,
                    color = Color.Red
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                items(tracks) { track ->

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onPlay(track)
                                }
                        ) {
                            Text(
                                text = track.title,
                                color = Color.White
                            )

                            Text(
                                text = track.artist,
                                color = Color.Gray
                            )
                        }

                        Text(
                            text = if (
                                track.url in favorites
                            ) "★" else "☆",
                            color = Color.White,
                            modifier = Modifier.clickable {
                                favorites =
                                    if (track.url in favorites) {
                                        favorites - track.url
                                    } else {
                                        favorites + track.url
                                    }
                            }
                        )
                    }

                    HorizontalDivider(
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}

suspend fun searchTracks(
    query: String
): List<Track> = withContext(Dispatchers.IO) {

    val client = OkHttpClient()
    val encoded = URLEncoder.encode(query, "UTF-8")
    val result = mutableListOf<Track>()

    // Audius
    try {
        val request = Request.Builder()
            .url(
                "https://discoveryprovider.audius.co/v1/tracks/search?query=$encoded&limit=20"
            )
            .build()

        client.newCall(request).execute().use { response ->

            if (response.isSuccessful) {
                val json = JSONObject(
                    response.body!!.string()
                )

                val data = json.getJSONArray("data")

                for (i in 0 until data.length()) {
                    val item = data.getJSONObject(i)

                    val id = item.getString("id")
                    val title = item.optString(
                        "title",
                        "Без названия"
                    )

                    val artist = item.optJSONObject("user")
                        ?.optString("name", "Audius")
                        ?: "Audius"

                    result.add(
                        Track(
                            title = title,
                            artist = artist,
                            url = "https://discoveryprovider.audius.co/v1/tracks/$id/stream"
                        )
                    )
                }
            }
        }
    } catch (_: Exception) {
        // Audius временно недоступен
    }

    // Internet Archive
    try {
        val request = Request.Builder()
            .url(
                "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&rows=10&page=1&output=json"
            )
            .build()

        client.newCall(request).execute().use { response ->

            if (response.isSuccessful) {
                val json = JSONObject(
                    response.body!!.string()
                )

                val docs = json
                    .getJSONObject("response")
                    .getJSONArray("docs")

                for (i in 0 until docs.length()) {
                    val item = docs.getJSONObject(i)

                    val id = item.optString("identifier")

                    if (id.isBlank()) continue

                    result.add(
                        Track(
                            title = item.optString(
                                "title",
                                id
                            ),
                            artist = "Internet Archive",
                            url = "https://archive.org/download/$id"
                        )
                    )
                }
            }
        }
    } catch (_: Exception) {
        // Internet Archive временно недоступен
    }

    result
}
