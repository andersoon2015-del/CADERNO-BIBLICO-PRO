package com.nexusplay.tv

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val background = Color(0xFF08101F)
private val accent = Color(0xFF4B9EFF)
private val cardColor = Color(0xFF152849)

data class Entry(
    val id: String,
    val title: String,
    val kind: String,
    val synopsis: String,
    val hasStream: Boolean
)

// API calls must not run on the main thread. The caller uses Dispatchers.IO.
private fun request(path: String, body: JSONObject? = null, token: String? = null): String {
    val connection = (URL(BuildConfig.API_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection)
    connection.connectTimeout = 10000
    connection.readTimeout = 10000
    if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
    if (body != null) {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
    }
    return try {
        val status = connection.responseCode
        val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (status !in 200..299) error("HTTP $status: $response")
        response
    } finally { connection.disconnect() }
}

private fun requestWithMethod(path: String, method: String, token: String): String {
    val connection = (URL(BuildConfig.API_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection)
    connection.connectTimeout = 10000
    connection.readTimeout = 10000
    connection.requestMethod = method
    connection.setRequestProperty("Authorization", "Bearer $token")
    return try {
        val status = connection.responseCode
        val result = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (status !in 200..299) error("HTTP $status: $result")
        result
    } finally { connection.disconnect() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusPlayApp() }
    }
}

@Composable
private fun NexusPlayApp() {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var token by remember { mutableStateOf<String?>(null) }
    var isLoggingIn by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var category by remember { mutableStateOf("home") }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteRefresh by remember { mutableIntStateOf(0) }
    var favoritePending by remember { mutableStateOf<Pair<String, String>?>(null) }
    var catalogQuery by remember { mutableStateOf("") }
    var catalogRefresh by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf<Entry?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val deviceId = remember {
        val prefs = context.getSharedPreferences("nexus_device", android.content.Context.MODE_PRIVATE)
        prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("device_id", it).apply()
        }
    }

    BackHandler(playing != null) { playing = null }
    BackHandler(playing == null && token != null && category != "home") { category = "home" }

    LaunchedEffect(token, catalogRefresh) {
        val activeToken = token ?: return@LaunchedEffect
        isRefreshing = true
        try {
            val data = withContext(Dispatchers.IO) { request("/catalog", token = activeToken) }
            val array = JSONArray(data)
            entries = (0 until array.length()).map { index ->
                val obj = array.getJSONObject(index)
                Entry(
                    obj.optString("id"), obj.optString("title"), obj.optString("kind"),
                    obj.optString("synopsis"), obj.optBoolean("has_stream", false)
                )
            }
            errorMessage = ""
        } catch (e: Exception) {
            errorMessage = e.message ?: "Não foi possível carregar o catálogo"
        } finally { isRefreshing = false }
    }

    LaunchedEffect(favoritePending) {
        val pending = favoritePending ?: return@LaunchedEffect
        try {
            val isFavorite = pending.first in favoriteIds
            withContext(Dispatchers.IO) {
                requestWithMethod("/favorites/${pending.first}", if (isFavorite) "DELETE" else "POST", pending.second)
            }
            favoriteRefresh++
        } catch (e: Exception) { errorMessage = e.message ?: "Não foi possível atualizar favorito" }
        finally { favoritePending = null }
    }
    LaunchedEffect(token, favoriteRefresh) {
        val activeToken = token ?: run { favoriteIds = emptySet(); return@LaunchedEffect }
        try {
            val data = withContext(Dispatchers.IO) { request("/favorites", token = activeToken) }
            val array = JSONArray(data)
            favoriteIds = (0 until array.length()).map { array.getString(it) }.toSet()
        } catch (_: Exception) { /* O catálogo continua acessível se os favoritos falharem. */ }
    }

    if (playing != null) {
        VideoScreen(playing!!, token ?: "", deviceId, onBack = { playing = null })
        return
    }

    // Início cinematográfico ocupa toda a tela, sem a barra de catálogo anterior.
    if (token != null && category == "home") {
        CinemaHome(onSelect = { selected ->
            when (selected) {
                "profile" -> { token = null; entries = emptyList(); category = "home"; errorMessage = "" }
                "history", "search", "record", "epg" -> errorMessage = "Este recurso ainda está em desenvolvimento"
                "favorites" -> { category = "favorites"; catalogQuery = ""; errorMessage = "" }
                else -> { category = selected; catalogQuery = ""; errorMessage = "" }
            }
        }, notice = errorMessage)
        return
    }

    Column(Modifier.fillMaxSize().background(background).padding(28.dp)) {
        if (token == null) {
            Text("NEXUS PLAY", color = accent, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(18.dp))
        }
        if (token == null) {
            Text("Acesse sua conta", color = Color.White)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(username, { username = it }, label = { Text("Usuário") }, singleLine = true)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(password, { password = it }, label = { Text("Senha") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            Spacer(Modifier.height(14.dp))
            Button(enabled = !isLoggingIn && username.isNotBlank() && password.isNotBlank(), onClick = { isLoggingIn = true }) {
                Text(if (isLoggingIn) "Entrando..." else "Entrar")
            }
            LaunchedEffect(isLoggingIn) {
                if (!isLoggingIn) return@LaunchedEffect
                try {
                    val credentials = JSONObject().put("username", username).put("password", password)
                    val data = withContext(Dispatchers.IO) { request("/auth/login", credentials) }
                    token = JSONObject(data).getString("token")
                    password = ""
                    errorMessage = ""
                } catch (e: Exception) { errorMessage = e.message ?: "Falha no login" }
                finally { isLoggingIn = false }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("NEXUS PLAY", color = accent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { playing = null; token = null; entries = emptyList(); category = "home" }) { Text("Sair") }
            }
            Spacer(Modifier.height(18.dp))
            run {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedButton(onClick = { category = "home" }) { Text("← Início") }
                    Text(when (category) { "live" -> "TV ao vivo"; "movie" -> "Filmes"; "series" -> "Séries"; "anime" -> "Animes"; "favorites" -> "Favoritos"; else -> "Catálogo" }, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = catalogQuery,
                        onValueChange = { catalogQuery = it },
                        label = { Text("Buscar nesta categoria") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { catalogRefresh++ }, enabled = !isRefreshing) {
                        Text(if (isRefreshing) "Atualizando..." else "Atualizar")
                    }
                }
                Spacer(Modifier.height(12.dp))
                val filtered = entries.filter {
                    (if (category == "favorites") it.id in favoriteIds else it.kind == category) && it.title.contains(catalogQuery.trim(), ignoreCase = true)
                }
                if (!isRefreshing && filtered.isEmpty()) {
                    Text(
                        if (catalogQuery.isNotBlank()) "Nenhum título corresponde à busca."
                        else "Nenhum conteúdo publicado nesta categoria.",
                        color = Color.LightGray,
                        modifier = Modifier.padding(vertical = 22.dp)
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { entry ->
                        var itemFocused by remember { mutableStateOf(false) }
                        Column(Modifier.fillMaxWidth()
                            .onFocusChanged { itemFocused = it.isFocused }
                            .border(if (itemFocused) 2.dp else 0.dp, if (itemFocused) Color.Cyan else Color.Transparent, RoundedCornerShape(12.dp))
                            .background(if (itemFocused) Color(0xFF224B7B) else cardColor, RoundedCornerShape(12.dp))
                            .clickable {
                                if (!entry.hasStream) errorMessage = "Este conteúdo não possui link de reprodução"
                                else playing = entry
                            }.padding(20.dp)) {
                            Text(entry.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                            if (entry.synopsis.isNotBlank()) Text(entry.synopsis, color = Color.LightGray, maxLines = 2)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                val activeToken = token ?: return@OutlinedButton
                                // Solicitação assíncrona: nunca executar HTTP na thread da interface.
                                favoritePending = entry.id to activeToken
                            }) { Text(if (entry.id in favoriteIds) "★ Remover favorito" else "☆ Favoritar") }
                        }
                    }
                }
            }
        }
        if (errorMessage.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(errorMessage, color = Color(0xFFFF9797))
        }
    }
}

/**
 * Tela aprovada preservada: arte 1648x928 e ações Android nativas.
 * O quadro usa escala proporcional, sem distorcer a imagem em TVs 4:3/21:9.
 * As áreas de toque e foco se ajustam à mesma escala do quadro central.
 */
private data class HomeAction(
    val id: String, val label: String,
    val left: Float, val top: Float, val width: Float, val height: Float
)
private val homeActions = listOf(
    HomeAction("live", "TV ao vivo", .031f, .338f, .247f, .313f),
    HomeAction("movie", "Filmes", .286f, .338f, .212f, .313f),
    HomeAction("series", "Séries", .508f, .338f, .220f, .313f),
    HomeAction("anime", "Animes", .738f, .338f, .235f, .313f),
    HomeAction("epg", "Guia EPG", .090f, .840f, .180f, .088f),
    HomeAction("record", "Gravação indisponível", .290f, .840f, .180f, .088f),
    HomeAction("favorites", "Minha lista", .490f, .840f, .200f, .088f),
    HomeAction("history", "Recentes", .710f, .840f, .210f, .088f),
    HomeAction("search", "Buscar", .625f, .065f, .055f, .075f),
    HomeAction("profile", "Perfil / sair da conta", .740f, .065f, .055f, .075f)
)

@Composable
private fun CinemaHome(onSelect: (String) -> Unit, notice: String = "") {
    val firstFocus = remember { FocusRequester() }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Color(0xFF020914)),
        contentAlignment = Alignment.Center
    ) {
        val imageRatio = 1648f / 928f
        val screenRatio = maxWidth.value / maxHeight.value
        val frameWidth = if (screenRatio > imageRatio) maxHeight * imageRatio else maxWidth
        val frameHeight = frameWidth / imageRatio
        Box(Modifier.size(frameWidth, frameHeight)) {
            Image(
                painter = painterResource(R.drawable.cinema_home),
                contentDescription = "Nexus Play: projetor de cinema, rolos de filme e pipoca",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            homeActions.forEachIndexed { index, action ->
                var focused by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .offset(x = frameWidth * action.left, y = frameHeight * action.top)
                        .size(width = frameWidth * action.width, height = frameHeight * action.height)
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .onFocusChanged { focused = it.isFocused }
                        .border(
                            width = if (focused) 3.dp else 0.dp,
                            color = if (focused) Color.Cyan else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .background(if (focused) Color(0x1825A5FF) else Color.Transparent, RoundedCornerShape(12.dp))
                        .semantics { contentDescription = action.label }
                        .clickable { onSelect(action.id) }
                )
            }
        }
        if (notice.isNotBlank()) {
            Text(
                notice,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(22.dp)
                    .background(Color(0xED101C31), RoundedCornerShape(12.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                color = Color.White,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
        }
    }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
}

@Composable
private fun VideoScreen(entry: Entry, token: String, deviceId: String, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var sessionId by remember(entry.id) { mutableStateOf<String?>(null) }
    var approvedUrl by remember(entry.id) { mutableStateOf<String?>(null) }
    var playError by remember(entry.id) { mutableStateOf("") }
    // Só inicia o ExoPlayer após o servidor conceder uma sessão de reprodução.
    LaunchedEffect(entry.id, token, deviceId) {
        try {
            val payload = JSONObject().put("content_id", entry.id).put("device_id", deviceId)
            val result = withContext(Dispatchers.IO) { request("/playback/start", payload, token) }
            val json = JSONObject(result)
            sessionId = json.getString("session_id")
            approvedUrl = json.getString("stream_url")
        } catch (e: Exception) { playError = e.message ?: "Não foi possível iniciar" }
    }
    // Heartbeat para manter a sessão válida enquanto o player está aberto.
    LaunchedEffect(sessionId) {
        val id = sessionId ?: return@LaunchedEffect
        while (isActive) {
            delay(30000)
            try {
                withContext(Dispatchers.IO) { request("/playback/$id/heartbeat", JSONObject(), token) }
            } catch (e: Exception) {
                playError = "Sessão encerrada ou conexão perdida: ${e.message ?: "erro"}"
                approvedUrl = null
                break
            }
        }
    }
    DisposableEffect(sessionId) {
        val id = sessionId
        onDispose {
            if (id != null) {
                // Encerramento best-effort; o TTL do backend cobre queda de conexão.
                Thread {
                    try { request("/playback/$id/stop", JSONObject(), token) } catch (_: Exception) { }
                }.start()
            }
        }
    }
    val stream = approvedUrl
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Button(onClick = onBack, modifier = Modifier.padding(12.dp)) { Text("Voltar") }
        if (playError.isNotBlank()) Text(playError, color = Color(0xFFFF9797), modifier = Modifier.padding(16.dp))
        else if (stream == null) Text("Autorizando reprodução...", color = Color.White, modifier = Modifier.padding(16.dp))
        else PlayerContent(stream)
    }
}

@Composable
private fun PlayerContent(stream: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember(stream) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(stream)))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = true } },
        update = { it.player = player }
    )
}
