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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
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
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.UUID
import java.security.MessageDigest
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

private val background = Color(0xFF08101F)
private val accent = Color(0xFF4B9EFF)
private val cardColor = Color(0xFF152849)
// Um único executor encerra sessões sem abrir uma nova thread a cada navegação.
private val playbackCleanupExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "nexus-playback-cleanup").apply { isDaemon = true }
}

// A versão debug pode apontar para uma API de teste na rede local da TV Box.
// A versão release usa exclusivamente o endpoint HTTPS incorporado na compilação.
@Volatile private var currentApiBaseUrl = BuildConfig.API_BASE_URL

data class AccountDetails(
    val username: String,
    val planName: String,
    val expiresAt: String?,
    val active: Boolean
)

data class Entry(
    val id: String,
    val title: String,
    val kind: String,
    val synopsis: String,
    val hasStream: Boolean
)

// Erros de autenticação são diferenciados de falhas de rede, sem exibir tokens ao usuário.
private class ApiHttpException(val status: Int) : Exception("HTTP $status")
private fun needsNewLogin(error: Exception): Boolean =
    error is ApiHttpException && (error.status == 401 || error.status == 403)

// Use the same URL restrictions for login and for connection diagnostics.
private fun validApiAddress(address: String): Boolean {
    val url = runCatching { URL(address) }.getOrNull() ?: return false
    return url.host.isNotBlank() &&
        (url.protocol == "https" || (BuildConfig.DEBUG && url.protocol == "http")) &&
        url.userInfo == null && url.query == null && url.ref == null &&
        (url.path.isEmpty() || url.path == "/")
}

// API calls must not run on the main thread. The caller uses Dispatchers.IO.
private fun request(path: String, body: JSONObject? = null, token: String? = null): String {
    val connection = (URL(currentApiBaseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection)
    connection.connectTimeout = 10000
    connection.readTimeout = 10000
    // Não encaminhar credenciais a servidores inesperados em redirecionamentos.
    connection.instanceFollowRedirects = false
    return try {
        if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val status = connection.responseCode
        val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (status !in 200..299) throw ApiHttpException(status)
        response
    } finally { connection.disconnect() }
}

private fun requestWithMethod(path: String, method: String, token: String): String {
    val connection = (URL(currentApiBaseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection)
    connection.connectTimeout = 10000
    connection.readTimeout = 10000
    // Não encaminhar credenciais a servidores inesperados em redirecionamentos.
    connection.instanceFollowRedirects = false
    return try {
        connection.requestMethod = method
        connection.setRequestProperty("Authorization", "Bearer $token")
        val status = connection.responseCode
        val result = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (status !in 200..299) throw ApiHttpException(status)
        result
    } finally { connection.disconnect() }
}

// A lista de recentes fica no próprio aparelho, isolada por usuário e sem armazenar senha.
private fun historyKey(username: String): String {
    val normalized = username.trim().lowercase(Locale.ROOT)
    val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
    return "recent_" + digest.joinToString("") { "%02x".format(it) }
}

private fun loadRecentIds(context: android.content.Context, username: String): List<String> {
    val value = context.getSharedPreferences("nexus_recent", android.content.Context.MODE_PRIVATE)
        .getString(historyKey(username), "[]") ?: "[]"
    return runCatching {
        val array = JSONArray(value)
        (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.distinct().take(30)
    }.getOrDefault(emptyList())
}

private fun saveRecentIds(context: android.content.Context, username: String, ids: List<String>) {
    val values = JSONArray()
    ids.distinct().take(30).forEach { values.put(it) }
    context.getSharedPreferences("nexus_recent", android.content.Context.MODE_PRIVATE)
        .edit().putString(historyKey(username), values.toString()).apply()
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
    val appContext = androidx.compose.ui.platform.LocalContext.current
    var serverUrl by remember {
        mutableStateOf(
            if (BuildConfig.DEBUG) appContext.getSharedPreferences("nexus_api", android.content.Context.MODE_PRIVATE)
                .getString("url", BuildConfig.API_BASE_URL) ?: BuildConfig.API_BASE_URL
            else BuildConfig.API_BASE_URL
        )
    }
    var token by remember { mutableStateOf<String?>(null) }
    var demoMode by remember { mutableStateOf(false) }
    var isLoggingIn by remember { mutableStateOf(false) }
    var isTestingServer by remember { mutableStateOf(false) }
    var serverTestMessage by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    var catalogUnavailable by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var category by remember { mutableStateOf("home") }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Histórico salvo localmente, separado por usuário autenticado.
    var recentIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var favoriteRefresh by remember { mutableIntStateOf(0) }
    var favoritePending by remember { mutableStateOf<Pair<String, String>?>(null) }
    var catalogQuery by remember { mutableStateOf("") }
    var catalogRefresh by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf<Entry?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var activeUsername by remember { mutableStateOf("") }
    var accountDetails by remember { mutableStateOf<AccountDetails?>(null) }
    var accountLoading by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf("") }
    var accountReload by remember { mutableIntStateOf(0) }
    var sessionNotice by remember { mutableStateOf("") }
    val deviceId = remember {
        val prefs = context.getSharedPreferences("nexus_device", android.content.Context.MODE_PRIVATE)
        prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("device_id", it).apply()
        }
    }

    // Retornar do vídeo busca alterações publicadas no painel enquanto a TV reproduzia.
    fun returnFromPlayback() {
        playing = null
        if (!demoMode && token != null) {
            catalogRefresh++
            if (category == "favorites") favoriteRefresh++
        }
    }
    BackHandler(playing != null) { returnFromPlayback() }
    BackHandler(playing == null && token != null && category != "home") { category = "home" }

    // Uma conta revogada, expirada ou com token inválido precisa refazer o login.
    // A falha de conexão comum mantém a sessão atual para permitir nova tentativa.
    fun resetExpiredLogin() {
        token = null
        demoMode = false
        playing = null
        entries = emptyList()
        catalogUnavailable = false
        favoriteIds = emptySet()
        recentIds = emptyList()
        activeUsername = ""
        accountDetails = null
        category = "home"
        password = ""
        sessionNotice = "Sua sessão terminou ou seu acesso venceu. Entre novamente ou contate o administrador."
        errorMessage = sessionNotice
    }

    LaunchedEffect(token, catalogRefresh) {
        val activeToken = token ?: return@LaunchedEffect
        if (demoMode) return@LaunchedEffect
        isRefreshing = true
        catalogUnavailable = false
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
            catalogUnavailable = false
            errorMessage = ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            entries = emptyList()
            if (needsNewLogin(e)) resetExpiredLogin()
            else {
                catalogUnavailable = true
                errorMessage = "Não foi possível carregar o catálogo. Verifique a conexão e tente atualizar."
            }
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
        } catch (e: Exception) {
            if (needsNewLogin(e)) resetExpiredLogin()
            else errorMessage = "Não foi possível atualizar favorito. Tente novamente."
        }
        finally { favoritePending = null }
    }
    LaunchedEffect(token, favoriteRefresh, demoMode) {
        if (demoMode) { favoriteIds = emptySet(); return@LaunchedEffect }
        val activeToken = token ?: run { favoriteIds = emptySet(); return@LaunchedEffect }
        try {
            val data = withContext(Dispatchers.IO) { request("/favorites", token = activeToken) }
            val array = JSONArray(data)
            favoriteIds = (0 until array.length()).map { array.getString(it) }.toSet()
        } catch (e: Exception) {
            if (needsNewLogin(e)) resetExpiredLogin()
            // Falhas de rede não devem impedir o catálogo.
        }
    }

    LaunchedEffect(token, category, accountReload) {
        if (category != "profile" || token == null) return@LaunchedEffect
        if (demoMode) {
            accountDetails = AccountDetails("Demonstração", "Plano ilustrativo", null, true)
            accountError = ""
            accountLoading = false
            return@LaunchedEffect
        }
        accountLoading = true
        accountError = ""
        try {
            val data = withContext(Dispatchers.IO) { request("/account", token = token) }
            val account = JSONObject(data)
            accountDetails = AccountDetails(
                account.optString("username"),
                account.optString("plan_name").takeUnless { it.isBlank() || it == "null" }
                    ?: "Sem plano atribuído",
                account.optString("expires_at").takeUnless { it.isBlank() || it == "null" },
                account.optBoolean("active", false)
            )
        } catch (e: Exception) {
            accountDetails = null
            if (needsNewLogin(e)) resetExpiredLogin()
            else accountError = "Não foi possível consultar sua conta. Confira a conexão e tente atualizar."
        } finally {
            accountLoading = false
        }
    }

    if (playing != null) {
        VideoScreen(playing!!, token ?: "", deviceId,
            onBack = { returnFromPlayback() }, onSessionExpired = { resetExpiredLogin() })
        return
    }

    // Início cinematográfico ocupa toda a tela, sem a barra de catálogo anterior.
    if (token != null && category == "home") {
        CinemaHome(onSelect = { selected ->
            when (selected) {
                "profile" -> { accountDetails = null; accountError = ""; accountReload++; category = "profile" }
                "record", "epg" -> errorMessage = "Este recurso ainda está em desenvolvimento"
                "history", "search" -> {
                    category = selected; catalogQuery = ""; errorMessage = ""
                    if (!demoMode) catalogRefresh++
                }
                "favorites" -> {
                    category = "favorites"; catalogQuery = ""; errorMessage = ""
                    if (!demoMode) { catalogRefresh++; favoriteRefresh++ }
                }
                else -> {
                    category = selected; catalogQuery = ""; errorMessage = ""
                    if (!demoMode) catalogRefresh++
                }
            }
        }, notice = if (demoMode) "MODO DEMONSTRAÇÃO • Sem transmissão real" else errorMessage)
        return
    }

    if (token != null && category == "profile") {
        AccountScreen(
            account = accountDetails,
            isLoading = accountLoading,
            error = accountError,
            demo = demoMode,
            onBack = { category = "home" },
            onRefresh = { accountReload++ },
            onLogout = {
                token = null
                demoMode = false
                entries = emptyList()
                recentIds = emptyList()
                activeUsername = ""
                accountDetails = null
                category = "home"
                errorMessage = ""
            }
        )
        return
    }

    if (token == null) {
        LoginScreen(
            username = username,
            password = password,
            serverUrl = serverUrl,
            onServerUrlChange = { serverUrl = it },
            loading = isLoggingIn,
            testingServer = isTestingServer,
            serverTestMessage = serverTestMessage,
            onTestServer = {
                val address = serverUrl.trim().trimEnd('/')
                if (!validApiAddress(address)) {
                    serverTestMessage = "Endereço inválido. Testes HTTP apenas no APK debug; produção exige HTTPS."
                } else {
                    currentApiBaseUrl = address
                    serverTestMessage = ""
                    isTestingServer = true
                }
            },
            error = errorMessage,
            onUsernameChange = { username = it },
            onPasswordChange = { password = it },
            onLogin = {
                val address = if (BuildConfig.DEBUG) serverUrl.trim().trimEnd('/') else BuildConfig.API_BASE_URL
                if (!validApiAddress(address)) {
                    errorMessage = "Informe um endereço válido: http://IP-DA-REDE:4000 ou https://seu-dominio"
                } else {
                    currentApiBaseUrl = address
                    if (BuildConfig.DEBUG) appContext.getSharedPreferences("nexus_api", android.content.Context.MODE_PRIVATE)
                        .edit().putString("url", address).apply()
                    errorMessage = ""
                    isLoggingIn = true
                }
            },
            onDemo = {
                demoMode = true
                recentIds = emptyList()
                activeUsername = ""
                token = "__visual_demo_only__"
                entries = demoEntries
                catalogUnavailable = false
                category = "home"
                errorMessage = ""
            }
        )
        LaunchedEffect(isTestingServer) {
            if (!isTestingServer) return@LaunchedEffect
            try {
                val result = withContext(Dispatchers.IO) { request("/ready") }
                serverTestMessage = if (JSONObject(result).optBoolean("ready", false))
                    "Servidor conectado e banco de dados disponível."
                else "Servidor respondeu, mas o banco ainda não está pronto."
            } catch (_: Exception) {
                serverTestMessage = "Sem conexão. Confira IP, porta, rede e se o servidor está ligado."
            } finally {
                isTestingServer = false
            }
        }
        LaunchedEffect(isLoggingIn) {
            if (!isLoggingIn) return@LaunchedEffect
            try {
                val credentials = JSONObject().put("username", username).put("password", password)
                val data = withContext(Dispatchers.IO) { request("/auth/login", credentials) }
                demoMode = false
                sessionNotice = ""
                token = JSONObject(data).getString("token")
                activeUsername = username
                recentIds = loadRecentIds(context, username)
                password = ""
                errorMessage = ""
            } catch (e: Exception) {
                errorMessage = when (e) {
                    is ApiHttpException -> when (e.status) {
                        401 -> "Usuário ou senha inválidos."
                        403 -> "Conta inativa ou vencida. Contate o administrador."
                        429 -> "Muitas tentativas de acesso. Tente novamente mais tarde."
                        else -> "Servidor indisponível para login (HTTP ${e.status})."
                    }
                    else -> "Não foi possível conectar. Confira a rede e o endereço do servidor."
                }
            } finally { isLoggingIn = false }
        }
        return
    }

    // Ao entrar no catálogo ou retornar do player, o controle remoto encontra o botão Voltar.
    val catalogBackFocus = remember(category) { FocusRequester() }
    LaunchedEffect(category) { catalogBackFocus.requestFocus() }
    Column(Modifier.fillMaxSize().background(background).padding(28.dp)) {
        run {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("NEXUS PLAY", color = accent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { playing = null; token = null; demoMode = false; entries = emptyList(); recentIds = emptyList(); activeUsername = ""; category = "home" }) { Text("Sair") }
            }
            Spacer(Modifier.height(18.dp))
            run {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    var catalogBackFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { category = "home" },
                        modifier = Modifier.focusRequester(catalogBackFocus)
                            .onFocusChanged { catalogBackFocused = it.isFocused }
                            .border(
                                if (catalogBackFocused) 3.dp else 0.dp,
                                if (catalogBackFocused) Color.Cyan else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                    ) { Text("Voltar ao início") }
                    Text(when (category) { "live" -> "TV ao vivo"; "movie" -> "Filmes"; "series" -> "Séries"; "anime" -> "Animes"; "favorites" -> "Favoritos"; "history" -> "Recentes"; "search" -> "Busca geral"; else -> "Catálogo" }, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = catalogQuery,
                        onValueChange = { catalogQuery = it },
                        label = { Text(if (category == "search") "Buscar em todo o catálogo" else "Buscar nesta categoria") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        catalogRefresh++
                        if (category == "favorites" && !demoMode) favoriteRefresh++
                    }, enabled = !isRefreshing) {
                        Text(if (isRefreshing) "Atualizando..." else "Atualizar")
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (isRefreshing && !demoMode) {
                    Text("Sincronizando catálogo com o servidor...", color = Color(0xFF90C8FF))
                    Spacer(Modifier.height(10.dp))
                }
                if (catalogUnavailable && !demoMode) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(cardColor, RoundedCornerShape(12.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Catálogo temporariamente indisponível", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Confira a conexão da TV Box. Sua conta continua conectada.", color = Color.LightGray)
                        OutlinedButton(onClick = {
                            catalogRefresh++
                            if (category == "favorites") favoriteRefresh++
                        }, enabled = !isRefreshing) { Text("Tentar novamente") }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                val filtered = entries.filter {
                    val inCategory = when (category) {
                        "favorites" -> it.id in favoriteIds
                        "history" -> it.id in recentIds
                        "search" -> true
                        else -> it.kind == category
                    }
                    inCategory && it.title.contains(catalogQuery.trim(), ignoreCase = true)
                }.let { results ->
                    if (category == "history") results.sortedBy { recentIds.indexOf(it.id) }
                    else results
                }
                if (demoMode) {
                    Text("DEMONSTRAÇÃO VISUAL • Catálogo ilustrativo, sem vídeos reais", color = Color(0xFF90C8FF), fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                }
                if (!isRefreshing && filtered.isEmpty() && !catalogUnavailable) {
                    Text(
                        if (catalogQuery.isNotBlank()) "Nenhum título corresponde à busca."
                        else if (category == "history") "Nenhum conteúdo recente disponível."
                        else if (category == "favorites") "Sua lista de favoritos está vazia."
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
                                if (demoMode) errorMessage = "Prévia visual: a reprodução estará disponível após configurar a API e publicar conteúdos autorizados."
                                else if (!entry.hasStream) errorMessage = "Este conteúdo não possui link de reprodução"
                                else {
                                    recentIds = (listOf(entry.id) + recentIds.filterNot { it == entry.id }).take(30)
                                    if (activeUsername.isNotBlank()) {
                                        saveRecentIds(context, activeUsername, recentIds)
                                    }
                                    playing = entry
                                }
                            }.padding(20.dp)) {
                            Text(entry.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                            if (!demoMode && !entry.hasStream) {
                                Text("Reprodução ainda não configurada", color = Color(0xFFFFC88A), fontSize = 12.sp)
                            }
                            if (entry.synopsis.isNotBlank()) Text(entry.synopsis, color = Color.LightGray, maxLines = 2)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(enabled = !demoMode, onClick = {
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

private val demoEntries = listOf(
    Entry("demo-live-1", "Canal de demonstração", "live", "Exemplo visual de canal — sem transmissão.", false),
    Entry("demo-movie-1", "Horizontes", "movie", "Filme ilustrativo para visualizar o catálogo.", false),
    Entry("demo-movie-2", "A Grande Jornada", "movie", "Título fictício — somente demonstração.", false),
    Entry("demo-series-1", "Mistérios do Espaço", "series", "Série ilustrativa para conhecer as telas.", false),
    Entry("demo-anime-1", "Lendas do Amanhã", "anime", "Anime fictício de demonstração.", false)
)

@Composable
private fun AccountScreen(
    account: AccountDetails?,
    isLoading: Boolean,
    error: String,
    demo: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(background).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Text("MINHA CONTA", color = accent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (demo) Text("MODO DEMONSTRAÇÃO — Informações ilustrativas.", color = Color(0xFFB8CBE9))
        if (isLoading) CircularProgressIndicator(color = accent)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFB0B0))
        if (account != null) {
            Column(
                Modifier.fillMaxWidth().background(cardColor, RoundedCornerShape(18.dp))
                    .padding(26.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text("Usuário: ${account.username}", color = Color.White, fontSize = 20.sp)
                Text("Plano: ${account.planName}", color = Color.White, fontSize = 18.sp)
                val expiry = account.expiresAt?.take(10) ?: "Sem vencimento definido"
                Text("Validade: $expiry", color = Color.White, fontSize = 18.sp)
                Text(if (account.active) "Conta ativa" else "Conta inativa",
                    color = if (account.active) Color(0xFF7CF0B8) else Color(0xFFFFB0B0))
                Text("Pagamentos e renovações são realizados manualmente pelo administrador.",
                    color = Color(0xFFB8CBE9), fontSize = 13.sp)
            }
        }
        val profileBackFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { profileBackFocus.requestFocus() }
        Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
            var backFocused by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.focusRequester(profileBackFocus)
                    .onFocusChanged { backFocused = it.isFocused }
                    .border(
                        if (backFocused) 3.dp else 0.dp,
                        if (backFocused) Color.Cyan else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
            ) { Text("Voltar ao início") }
            OutlinedButton(onClick = onRefresh, enabled = !isLoading) { Text("Atualizar dados") }
            Button(onClick = onLogout) { Text("Sair da conta") }
        }
    }
}

@Composable
private fun LoginScreen(
    username: String,
    password: String,
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    loading: Boolean,
    testingServer: Boolean,
    serverTestMessage: String,
    onTestServer: () -> Unit,
    error: String,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onDemo: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF060D1C))) {
        Image(
            painter = painterResource(R.drawable.cinema_home),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.38f
        )
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(
            Color(0xF7081124), Color(0xDB0A1730), Color(0xB9091020)
        ))))
        val compact = maxWidth < 700.dp
        val panelWidth = if (compact) maxWidth * 0.88f else 475.dp
        Column(
            modifier = Modifier.align(Alignment.Center).width(panelWidth)
                .heightIn(max = maxHeight * 0.96f)
                .verticalScroll(rememberScrollState())
                .background(Color(0xEC0B1932), RoundedCornerShape(26.dp))
                .border(1.dp, Color(0x884B9EFF), RoundedCornerShape(26.dp))
                .padding(horizontal = if (compact) 24.dp else 34.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("NEXUS", fontSize = if (compact) 29.sp else 38.sp, fontWeight = FontWeight.ExtraBold,
                color = Color.White, letterSpacing = 4.sp)
            Text("P L A Y", color = Color(0xFF50BFFF), fontSize = 17.sp, letterSpacing = 5.sp)
            Spacer(Modifier.height(10.dp))
            Text("Seu cinema começa aqui", color = Color(0xFFD0DCEC), fontSize = 14.sp)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = username, onValueChange = onUsernameChange,
                label = { Text("Usuário") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedLabelColor = Color(0xFF86C8FF), unfocusedLabelColor = Color(0xFFBCD0E9),
                    focusedBorderColor = Color(0xFF48A8FF), unfocusedBorderColor = Color(0xFF56708E)
                )
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password, onValueChange = onPasswordChange,
                label = { Text("Senha") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedLabelColor = Color(0xFF86C8FF), unfocusedLabelColor = Color(0xFFBCD0E9),
                    focusedBorderColor = Color(0xFF48A8FF), unfocusedBorderColor = Color(0xFF56708E)
                )
            )
            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = onServerUrlChange,
                    label = { Text("Endereço da API (teste)") },
                    supportingText = { Text("TV Box: http://IP-DO-PC:4000 • Emulador: http://10.0.2.2:4000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onTestServer,
                    enabled = !loading && !testingServer,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (testingServer) "Verificando servidor..." else "Testar conexão com o servidor") }
                if (serverTestMessage.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(serverTestMessage, color = Color(0xFFACD6F6), fontSize = 12.sp)
                }
            }
            if (error.isNotBlank()) {
                Spacer(Modifier.height(9.dp))
                Text(error, color = Color(0xFFFFB5B5), fontSize = 12.sp)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                enabled = !loading && username.isNotBlank() && password.isNotBlank(),
                onClick = onLogin, modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0878DE))
            ) { Text(if (loading) "Conectando..." else "ENTRAR", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onDemo, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text("Explorar demonstração")
            }
            Spacer(Modifier.height(8.dp))
            Text("Demonstração sem login, sem vídeos e sem acesso a dados reais.",
                color = Color(0xFF9CB1CA), fontSize = 11.sp, textAlign = TextAlign.Center)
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
private fun VideoScreen(entry: Entry, token: String, deviceId: String,
    onBack: () -> Unit, onSessionExpired: () -> Unit) {
    var sessionId by remember(entry.id) { mutableStateOf<String?>(null) }
    var approvedUrl by remember(entry.id) { mutableStateOf<String?>(null) }
    var playError by remember(entry.id) { mutableStateOf("") }
    var authorizationAttempt by remember(entry.id) { mutableIntStateOf(0) }

    // Somente o servidor autorizado concede a URL e uma sessão de reprodução.
    LaunchedEffect(entry.id, token, deviceId, authorizationAttempt) {
        sessionId = null
        approvedUrl = null
        playError = ""
        try {
            val payload = JSONObject().put("content_id", entry.id).put("device_id", deviceId)
            val result = withContext(Dispatchers.IO) { request("/playback/start", payload, token) }
            val json = JSONObject(result)
            sessionId = json.getString("session_id")
            approvedUrl = json.getString("stream_url")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (needsNewLogin(e)) onSessionExpired()
            else playError = when (e) {
                is ApiHttpException -> when (e.status) {
                    404 -> "Este conteúdo está indisponível. Volte ao catálogo."
                    429 -> "Limite de duas reproduções simultâneas atingido. Encerre outra reprodução e tente novamente."
                    else -> "Não foi possível autorizar a reprodução (HTTP ${e.status})."
                }
                else -> "Não foi possível autorizar a reprodução. Verifique sua conexão."
            }
        }
    }

    // A validade da sessão é renovada enquanto o reprodutor permanece aberto.
    LaunchedEffect(sessionId) {
        val id = sessionId ?: return@LaunchedEffect
        while (isActive) {
            delay(30000)
            try {
                withContext(Dispatchers.IO) {
                    request("/playback/$id/heartbeat", JSONObject(), token)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is ApiHttpException && e.status == 403) {
                    // Uma sessão de playback pode expirar sem invalidar o login do usuário.
                    playError = "A sessão de reprodução terminou. Selecione Tentar novamente."
                    approvedUrl = null
                    sessionId = null
                } else if (needsNewLogin(e)) {
                    onSessionExpired()
                } else {
                    playError = "Conexão com o servidor interrompida. Tente novamente."
                    approvedUrl = null
                    sessionId = null
                }
                break
            }
        }
    }
    DisposableEffect(sessionId) {
        val id = sessionId
        onDispose {
            if (id != null) {
                // Encerramento best-effort fora da UI; o TTL cobre quedas inesperadas.
                playbackCleanupExecutor.execute {
                    try { request("/playback/$id/stop", JSONObject(), token) }
                    catch (_: Exception) { }
                }
            }
        }
    }

    val stream = approvedUrl
    val playerBackFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { playerBackFocus.requestFocus() }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            var playerBackFocused by remember { mutableStateOf(false) }
            Button(
                onClick = onBack,
                modifier = Modifier.focusRequester(playerBackFocus)
                    .onFocusChanged { playerBackFocused = it.isFocused }
                    .border(
                        if (playerBackFocused) 3.dp else 0.dp,
                        if (playerBackFocused) Color.Cyan else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
            ) { Text("Voltar") }
            Text(entry.title, color = Color.White, maxLines = 1)
        }
        when {
            playError.isNotBlank() -> Column(
                Modifier.fillMaxWidth().padding(26.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                val retryFocus = remember { FocusRequester() }
                var retryFocused by remember { mutableStateOf(false) }
                LaunchedEffect(playError) { retryFocus.requestFocus() }
                Text(playError, color = Color(0xFFFFB0B0))
                Button(
                    onClick = { authorizationAttempt++ },
                    modifier = Modifier.focusRequester(retryFocus)
                        .onFocusChanged { retryFocused = it.isFocused }
                        .border(
                            if (retryFocused) 3.dp else 0.dp,
                            if (retryFocused) Color.Cyan else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                ) { Text("Tentar novamente") }
            }
            stream == null -> Row(Modifier.padding(26.dp),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = accent)
                Text("Autorizando reprodução...", color = Color.White)
            }
            else -> PlayerContent(stream, authorizationAttempt, onReconnect = { authorizationAttempt++ })
        }
    }
}

@Composable
private fun PlayerContent(stream: String, playbackGeneration: Int, onReconnect: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // A URL pode se repetir após nova autorização. Cada tentativa deve usar um player novo.
    var playbackError by remember(stream, playbackGeneration) { mutableStateOf(false) }
    var playbackErrorMessage by remember(stream, playbackGeneration) { mutableStateOf("") }
    var buffering by remember(stream, playbackGeneration) { mutableStateOf(true) }
    // playWhenReady representa a intenção de reproduzir, inclusive durante buffering.
    var playWhenReady by remember(stream, playbackGeneration) { mutableStateOf(true) }
    val player = remember(stream, playbackGeneration) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(stream)))
        }
    }
    // Não deixar áudio/vídeo reproduzindo quando a TV Box abre outro aplicativo.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        var resumeWhenForeground = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    // Mesmo em buffering, preservar a intenção de reproduzir ao retornar.
                    resumeWhenForeground = player.playWhenReady
                    player.pause()
                }
                Lifecycle.Event.ON_START -> {
                    if (resumeWhenForeground) {
                        resumeWhenForeground = false
                        player.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(ready: Boolean, reason: Int) {
                playWhenReady = ready
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING ||
                    playbackState == Player.STATE_IDLE
            }
            override fun onPlayerError(error: PlaybackException) {
                playbackErrorMessage = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "A conexão com a internet falhou durante a reprodução."
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                        "A transmissão não está disponível no endereço configurado."
                    PlaybackException.ERROR_CODE_DECODING_FAILED ->
                        "Esta TV Box não conseguiu decodificar o vídeo."
                    else -> "O vídeo não pôde ser reproduzido. Confira a transmissão e tente novamente."
                }
                playbackError = true
                buffering = false
            }
        }
        player.addListener(listener)
        player.prepare()
        player.playWhenReady = true
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                }
            },
            update = { it.player = player }
        )
        // Alternativa acessível ao controle interno do Media3 para TV Box.
        if (!playbackError) {
            var pauseFocused by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = { if (player.playWhenReady) player.pause() else player.play() },
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 16.dp)
                    .onFocusChanged { pauseFocused = it.isFocused }
                    .border(if (pauseFocused) 3.dp else 0.dp,
                        if (pauseFocused) Color.Cyan else Color.Transparent,
                        RoundedCornerShape(12.dp))
                    .background(Color(0xE0091428), RoundedCornerShape(12.dp))
            ) { Text(if (playWhenReady) "Pausar" else "Reproduzir", color = Color.White) }
        }
        if (buffering && !playbackError) {
            Row(
                Modifier.align(Alignment.Center)
                    .background(Color(0xD9091428), RoundedCornerShape(14.dp))
                    .padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(color = accent)
                Text("Carregando vídeo...", color = Color.White)
            }
        }
        if (playbackError) {
            Column(
                Modifier.align(Alignment.Center)
                    .background(Color(0xED091428), RoundedCornerShape(14.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                val mediaRetryFocus = remember { FocusRequester() }
                var mediaRetryFocused by remember { mutableStateOf(false) }
                LaunchedEffect(playbackError) {
                    if (playbackError) mediaRetryFocus.requestFocus()
                }
                Text(playbackErrorMessage, color = Color.White)
                Button(
                    // Reautorizar no servidor também renova URLs de transmissão expiradas.
                    onClick = onReconnect,
                    modifier = Modifier.focusRequester(mediaRetryFocus)
                        .onFocusChanged { mediaRetryFocused = it.isFocused }
                        .border(
                            if (mediaRetryFocused) 3.dp else 0.dp,
                            if (mediaRetryFocused) Color.Cyan else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                ) { Text("Tentar novamente") }
            }
        }
    }
}
