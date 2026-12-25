
package com.openwave.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        setContent {
            OpenWaveScreen(
                player = player
            )
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
fun OpenWaveScreen(player: ExoPlayer) {

    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var playing by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(setOf<String>()) }
    var tab by remember { mutableStateOf("Главная") }

    val scope = rememberCoroutineScope()

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
        }
    }

    fun loadTrending() {
        scope.launch {
            loading = true
            error = ""
            try {
                tracks = AudiusApi.trending()
            } catch (e: Exception) {
                error = e.message ?: "Ошибка загрузки"
            } finally {
                loading = false
            }
        }
    }

    fun search() {
        if (query.isBlank()) return

        scope.launch {
            loading = true
            error = ""
            try {
                tracks = AudiusApi.search(query)
            } catch (e: Exception) {
                error = e.message ?: "Ошибка поиска"
            } finally {
                loading = false
            }
        }
    }

    fun playTrack(track: Track) {
        currentTrack = track
        player.setMediaItem(MediaItem.fromUri(track.streamUrl))
        player.prepare()
        player.play()
    }

    LaunchedEffect(Unit) {
        loadTrending()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Color.Black,
            surface = Color(0xFF151515),
            primary = Color.White
        )
    ) {
        Scaffold(
            containerColor = Color.Black,
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF111111)
                ) {
                    listOf("Главная", "Поиск", "Избранное").forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = {
                                tab = item
                                if (item == "Главная") loadTrending()
                            },
                            icon = {
                                Text(
                                    when (item) {
                                        "Главная" -> "⌂"
                                        "Поиск" -> "⌕"
                                        else -> "♡"
                                    },
                                    fontSize = 23.sp
                                )
                            },
                            label = { Text(item) }
                        )
                    }
                }
            }
        ) { padding ->

            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 18.dp)
            ) {

                Spacer(Modifier.height(22.dp))

                Text(
                    "OPENWAVE",
                    color = Color.White,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Black
                )

                Text(
                    "ТВОЯ МУЗЫКА. БЕЗ ГРАНИЦ.",
                    color = Color.Gray,
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(22.dp))

                if (tab == "Поиск") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Песня или исполнитель") },
                        singleLine = true
                    )

                    Button(
                        onClick = { search() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("НАЙТИ")
                    }
                }

                Text(
                    when (tab) {
                        "Главная" -> "ПОПУЛЯРНОЕ"
                        "Поиск" -> "РЕЗУЛЬТАТЫ ПОИСКА"
                        else -> "ИЗБРАННОЕ"
                    },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 16.dp)
                )

                if (loading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                if (error.isNotBlank()) {
                    Text(error, color = Color.Red)
                }

                val visibleTracks = if (tab == "Избранное") {
                    tracks.filter { it.id in favorites }
                } else {
                    tracks
                }

                LazyColumn(
                    modifier = Modifier.weight(1f)
                ) {
                    items(visibleTracks, key = { it.id }) { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { playTrack(track) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(54.dp)
                                    .background(
                                        Color(0xFF292929),
                                        RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("♫", color = Color.White, fontSize = 25.sp)
                            }

                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(start = 12.dp)
                            ) {
                                Text(
                                    track.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    track.artist,
                                    color = Color.Gray,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }

                            Text(
                                if (track.id in favorites) "♥" else "♡",
                                color = Color.White,
                                fontSize = 23.sp,
                                modifier = Modifier.clickable {
                                    favorites =
                                        if (track.id in favorites)
                                            favorites - track.id
                                        else favorites + track.id
                                }
                            )
                        }

                        HorizontalDivider(color = Color.DarkGray)
                    }
                }

                currentTrack?.let { track ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF202020), RoundedCornerShape(12.dp))
                            .clickable {
                                if (playing) player.pause() else player.play()
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                track.title,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                track.artist,
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }

                        Text(
                            if (playing) "Ⅱ" else "▶",
                            color = Color.White,
                            fontSize = 25.sp
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
