package com.jwflix.mobile.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jwflix.mobile.AppGraph
import com.jwflix.mobile.BuildConfig
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.AccountInfo
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.valueOrNull
import com.jwflix.mobile.ui.Navigator
import com.jwflix.mobile.ui.components.glass
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Palette
import com.jwflix.mobile.ui.theme.Palettes
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(graph: AppGraph, session: Session, navigator: Navigator) {
    val info by session.info.collectAsStateWithLifecycle()
    val adult by graph.settings.showAdult.collectAsStateWithLifecycle()
    val theme by graph.settings.theme.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { graph.refreshInfo() }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ajustes", navigator::back)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .widthIn(max = 640.dp)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            AccountCard(session, info)
            Group("Cores") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Palettes.forEach { item -> ThemeSwatch(item, item.id == theme, Modifier.weight(1f)) { graph.settings.setTheme(item.id) } }
                }
            }
            Group("Conteúdo") {
                Column(Modifier.glass()) {
                    Line(Icons.List, "Listas da tela inicial", "Escolha quais aparecem e em que ordem") { navigator.go("rows") }
                    SwitchLine("Mostrar categorias adultas", adult) { graph.settings.setShowAdult(it) }
                    Line(Icons.Refresh, "Atualizar o catálogo", sizes(session)) { session.catalog.refresh(force = true) }
                }
            }
            Group("Neste aparelho") {
                Column(Modifier.glass()) {
                    Line(Icons.Close, "Limpar histórico", "Apaga o que você assistiu e onde parou") { asking = "history" }
                    Line(Icons.Logout, "Sair da conta", "Sua lista e seu histórico ficam guardados para quando voltar") { asking = "logout" }
                }
            }
            Text(
                "JWFlix ${BuildConfig.VERSION_NAME}. O app só toca a lista que você informa, e não vem com nenhum canal ou filme.",
                Modifier.padding(vertical = 28.dp),
                color = palette.soft,
                style = Type.small,
            )
        }
    }

    asking?.let { what ->
        val logout = what == "logout"
        AlertDialog(
            onDismissRequest = { asking = null },
            containerColor = palette.surfaceHigh,
            title = { Text(if (logout) "Sair da conta?" else "Limpar histórico?", color = palette.text, style = Type.section) },
            text = {
                Text(
                    if (logout) "Você vai precisar digitar o servidor, o usuário e a senha para entrar de novo."
                    else "Isso apaga o \"continuar assistindo\" e não dá para desfazer. Sua lista não muda.",
                    color = palette.soft,
                    style = Type.body,
                )
            },
            confirmButton = {
                TextButton({
                    asking = null
                    if (logout) graph.logout() else session.library.clearHistory()
                }) { Text(if (logout) "Sair" else "Limpar", color = palette.error, style = Type.label) }
            },
            dismissButton = { TextButton({ asking = null }) { Text("Cancelar", color = palette.text, style = Type.label) } },
        )
    }
}

@Composable
private fun sizes(session: Session): String {
    val counts = listOf(Kind.LIVE to "canais", Kind.MOVIE to "filmes", Kind.SERIES to "séries").mapNotNull { (kind, label) ->
        val load by session.catalog.catalog(kind).collectAsStateWithLifecycle()
        load.valueOrNull?.items?.size?.let { "$it $label" }
    }
    return if (counts.isEmpty()) "Carregando" else counts.joinToString(", ")
}

@Composable
private fun AccountCard(session: Session, info: AccountInfo?) {
    Column(Modifier.fillMaxWidth().glass(24.dp).padding(20.dp)) {
        Text(session.account.user, color = palette.text, style = Type.section, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            session.account.base.substringAfter("://"),
            Modifier.padding(top = 2.dp),
            color = palette.soft,
            style = Type.small,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (info != null) Row(Modifier.padding(top = 18.dp)) {
            Fact("Validade", info.expiresAtSec?.let(::date) ?: "Sem data", Modifier.weight(1f))
            Fact("Telas em uso", "${info.activeConnections ?: 0} de ${info.maxConnections ?: "?"}", Modifier.weight(1f))
        }
        if (!session.account.isEncrypted) Text(
            "Este servidor usa http, sem criptografia. Evite usar aqui uma senha que você usa em outro lugar.",
            Modifier.padding(top = 16.dp),
            color = palette.soft,
            style = Type.small,
        )
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = palette.soft, style = Type.small)
        Text(value, color = palette.text, style = Type.item)
    }
}

private fun date(seconds: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy").format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()))

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, Modifier.padding(top = 28.dp, bottom = 12.dp), color = palette.text, style = Type.section)
    content()
}

@Composable
private fun ThemeSwatch(item: Palette, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ring by animateColorAsState(if (active) item.accentLight else Color.White.copy(alpha = 0.08f), label = "anel")
    Column(
        modifier.pressable(role = Role.RadioButton, onClick = onClick).semantics { selected = active },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(item.accent, item.background)))
                .border(2.dp, ring, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) { if (active) Icon(Icons.Check, null, Modifier.size(22.dp), Color.White) }
        Text(item.label, Modifier.padding(top = 7.dp), color = if (active) palette.text else palette.soft, style = Type.label)
    }
}

@Composable
private fun Line(icon: ImageVector, title: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(depth = 0.98f, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(21.dp), palette.accentLight)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, style = Type.item)
            Text(text, Modifier.padding(top = 2.dp), color = palette.soft, style = Type.small)
        }
    }
}

@Composable
private fun SwitchLine(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(role = Role.Switch, depth = 0.98f) { onChange(!on) }
            .semantics { stateDescription = if (on) "Ligado" else "Desligado" }
            .padding(horizontal = 18.dp)
            .heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (on) Icons.Eye else Icons.EyeOff, null, Modifier.size(21.dp), palette.accentLight)
        Spacer(Modifier.width(16.dp))
        Text(title, Modifier.weight(1f), color = palette.text, style = Type.item)
        Toggle(on)
    }
}

@Composable
fun Toggle(on: Boolean) {
    val track by animateColorAsState(if (on) palette.accent else Color.White.copy(alpha = 0.16f), label = "trilho")
    val x by animateDpAsState(if (on) 21.dp else 3.dp, label = "botão")
    Box(Modifier.size(width = 46.dp, height = 28.dp).clip(CircleShape).background(track), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.offset(x = x).size(22.dp).background(Color.White, CircleShape))
    }
}
