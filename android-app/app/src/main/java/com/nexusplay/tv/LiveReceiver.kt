package com.nexusplay.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val panel = Color(0xFF142743)
private val highlight = Color(0xFF64B6FF)

private data class ProgramInfo(
    val now: String?,
    val start: String?,
    val end: String?,
    val next: String?
)

private fun clean(value: String): String? =
    value.takeIf { it.isNotBlank() && it != "null" }

private fun timeLabel(value: String?): String {
    if (value == null) return "--:--"
    return try {
        DateTimeFormatter.ofPattern("HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.parse(value))
    } catch (_: Exception) { "--:--" }
}

private fun progress(start: String?, end: String?): Float {
    if (start == null || end == null) return 0f
    return try {
        val a = Instant.parse(start).toEpochMilli()
        val b = Instant.parse(end).toEpochMilli()
        if (b <= a) 0f else ((System.currentTimeMillis() - a).toFloat() / (b - a))
            .coerceIn(0f, 1f)
    } catch (_: Exception) { 0f }
}

/** Categorias, canais, informações EPG e player ficam numa tela só. */
@Composable
internal fun LiveReceiver(
    entries: List<Entry>,
    token: String,
    demoMode: Boolean,
    deviceId: String,
    onHome: () -> Unit,
    onReload: () -> Unit
) {
    val groups = remember(entries) {
        listOf("Todos") + entries.map { it.groupName.ifBlank { "Outros" } }.distinct().sorted()
    }
    var selectedGroup by remember { mutableStateOf("Todos") }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Entry?>(null) }
    var guide by remember { mutableStateOf<Map<String, ProgramInfo>>(emptyMap()) }
    var guideError by remember { mutableStateOf("") }
    var epgRefresh by remember { mutableIntStateOf(0) }

    BackHandler(enabled = selected != null) { selected = null }

    LaunchedEffect(token, demoMode, epgRefresh) {
        if (demoMode) {
            guide = emptyMap()
        } else try {
            val response = withContext(Dispatchers.IO) { request("/epg", token = token) }
            val json = JSONArray(response)
            val result = mutableMapOf<String, ProgramInfo>()
            for (index in 0 until json.length()) {
                val item = json.getJSONObject(index)
                result[item.optString("content_id")] = ProgramInfo(
                    clean(item.optString("current_title")),
                    clean(item.optString("current_start")),
                    clean(item.optString("current_end")),
                    clean(item.optString("next_title"))
                )
            }
            guide = result
            guideError = ""
        } catch (_: Exception) {
            guideError = "EPG indisponível"
            guide = emptyMap()
        }
    }

    val visible = entries.filter {
        (selectedGroup == "Todos" || it.groupName.ifBlank { "Outros" } == selectedGroup) &&
            it.title.contains(search.trim(), ignoreCase = true)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF081222)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NEXUS PLAY", color = highlight, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(18.dp))
            Text("TV AO VIVO", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { epgRefresh++; onReload() }) {
                Text("Atualizar", color = highlight)
            }
            TextButton(onClick = onHome) {
                Text("Voltar ao início", color = Color.White)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.weight(0.20f).fillMaxHeight()
                    .background(panel, RoundedCornerShape(12.dp)).padding(7.dp)
            ) {
                Text("CATEGORIAS", color = highlight, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(7.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(groups, key = { it }) { group ->
                        Text(group, color = Color.White, fontSize = 13.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    if (group == selectedGroup) Color(0xFF23568D)
                                    else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedGroup = group }
                                .padding(11.dp))
                    }
                }
            }

            Column(
                Modifier.weight(0.32f).fillMaxHeight()
                    .background(panel, RoundedCornerShape(12.dp)).padding(8.dp)
            ) {
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    label = { Text("Buscar canal") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(visible.size.toString() + " canais", color = Color.LightGray,
                    fontSize = 12.sp, modifier = Modifier.padding(vertical = 7.dp))
                if (visible.isEmpty()) Text("Nenhum canal encontrado.", color = Color.LightGray)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(visible, key = { it.id }) { channel ->
                        val info = guide[channel.id]
                        Row(
                            Modifier.fillMaxWidth()
                                .background(
                                    if (selected?.id == channel.id) Color(0xFF23568D)
                                    else Color(0xFF1B324F),
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    if (selected?.id == channel.id) 1.dp else 0.dp,
                                    if (selected?.id == channel.id) highlight else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selected = channel }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(42.dp).background(Color(0xFF102039),
                                    RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (channel.logoUrl != null) {
                                    AsyncImage(
                                        model = channel.logoUrl,
                                        contentDescription = "Logo do canal",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(3.dp)
                                    )
                                } else {
                                    Text("TV", color = highlight, fontSize = 12.sp)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(channel.title, color = Color.White,
                                    fontSize = 13.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text(info?.now ?: "Programação indisponível",
                                    color = Color.LightGray, fontSize = 11.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            Column(
                Modifier.weight(0.48f).fillMaxHeight()
                    .background(panel, RoundedCornerShape(12.dp)).padding(10.dp)
            ) {
                val channel = selected
                Text(channel?.title ?: "Selecione um canal", color = Color.White,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (channel == null) {
                    Box(
                        Modifier.fillMaxSize().background(Color(0xFF0A1426),
                            RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Selecione um canal para assistir aqui.",
                            color = Color.LightGray)
                    }
                } else {
                    val info = guide[channel.id]
                    Text("AGORA: " + (info?.now ?: "Programação indisponível"),
                        color = highlight, fontSize = 13.sp, maxLines = 2)
                    Text("A SEGUIR: " + (info?.next ?: "Programação indisponível"),
                        color = Color.LightGray, fontSize = 12.sp, maxLines = 2)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.fillMaxWidth().height(5.dp)
                            .background(Color(0xFF294362), RoundedCornerShape(3.dp))
                    ) {
                        Box(Modifier.fillMaxWidth(progress(info?.start, info?.end))
                            .fillMaxHeight()
                            .background(highlight, RoundedCornerShape(3.dp)))
                    }
                    Text(timeLabel(info?.start) + " — " + timeLabel(info?.end),
                        color = Color.LightGray, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    when {
                        demoMode -> Box(
                            Modifier.fillMaxSize().background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) { Text("Demonstração visual • Sem transmissão real", color = Color.White) }
                        !channel.hasStream -> Text("Canal sem reprodução cadastrada.",
                            color = Color.LightGray)
                        else -> Box(Modifier.fillMaxSize()) {
                            VideoScreen(channel, token, deviceId, onBack = { selected = null })
                        }
                    }
                }
                if (guideError.isNotBlank()) {
                    Text(guideError, color = Color(0xFFFFC28A), fontSize = 12.sp)
                }
            }
        }
    }
}
