package com.jwflix.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jwflix.mobile.AppGraph
import com.jwflix.mobile.data.xtream.Account
import com.jwflix.mobile.data.xtream.XtreamUrls
import com.jwflix.mobile.friendlyError
import com.jwflix.mobile.ui.components.Logo
import com.jwflix.mobile.ui.components.PrimaryButton
import com.jwflix.mobile.ui.components.RoundButton
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(graph: AppGraph) {
    // A senha fica só na memória da tela (remember), nunca no estado salvo pelo sistema.
    var server by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var filled by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(650)
        rise.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }

    fun fill(account: Account) {
        server = account.base
        user = account.user
        pass = account.pass
        filled = true
    }

    fun submit() {
        if (loading) return
        // Link digitado letra por letra: só dá para saber que ele está completo agora.
        if (user.isBlank() || pass.isBlank()) XtreamUrls.fromPlaylistLink(server)?.let(::fill)
        if (server.isBlank() || user.isBlank() || pass.isBlank()) {
            error = "Preencha o servidor, o usuário e a senha."
            return
        }
        focus.clearFocus()
        error = null
        loading = true
        scope.launch {
            try {
                graph.login(server, user.trim(), pass.trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mostrar o servidor tentado deixa um erro de digitação à vista. Usuário e senha não aparecem.
                error = friendlyError(e) + (XtreamUrls.hostOf(server)?.let { " Servidor tentado: $it" } ?: "")
            } finally {
                loading = false
            }
        }
    }

    Box(Modifier.fillMaxSize().imePadding().systemBarsPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .widthIn(max = 440.dp)
                .padding(horizontal = 28.dp, vertical = 32.dp),
        ) {
            Logo(Modifier.width(230.dp), animated = true)
            Spacer(Modifier.height(30.dp))
            Column(
                Modifier.graphicsLayer {
                    alpha = rise.value
                    translationY = (1f - rise.value) * 60f
                },
            ) {
                Text("Entre com a sua lista", color = palette.text, style = Type.screen)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Use os dados Xtream Codes do seu provedor. Se você tem o link da lista, cole no primeiro campo que o resto se preenche.",
                    color = palette.soft,
                    style = Type.body,
                )
                Spacer(Modifier.height(26.dp))
                Field(
                    label = "Servidor ou link da lista",
                    hint = "http://servidor.com:8080",
                    value = server,
                    keyboard = typing(KeyboardType.Uri, ImeAction.Next),
                    onNext = { focus.moveFocus(FocusDirection.Down) },
                ) { text ->
                    error = null
                    // Só um texto que entrou de uma vez é um link colado. Enquanto a pessoa digita,
                    // a senha ainda está pela metade e preencher agora cortaria o resto.
                    val pasted = text.length - server.length > 8
                    val account = if (pasted) XtreamUrls.fromPlaylistLink(text) else null
                    if (account == null) {
                        server = text
                        filled = false
                    } else {
                        fill(account)
                    }
                }
                AnimatedVisibility(filled) {
                    Text(
                        "Achei seus dados no link. É só entrar.",
                        Modifier.padding(top = 8.dp),
                        color = palette.accentLight,
                        style = Type.small,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Field(
                    label = "Usuário",
                    hint = "",
                    value = user,
                    keyboard = typing(KeyboardType.Ascii, ImeAction.Next),
                    onNext = { focus.moveFocus(FocusDirection.Down) },
                ) { user = it; error = null }
                Spacer(Modifier.height(14.dp))
                Field(
                    label = "Senha",
                    hint = "",
                    value = pass,
                    keyboard = typing(KeyboardType.Password, ImeAction.Go),
                    onNext = ::submit,
                    hidden = !showPass,
                    trailing = {
                        RoundButton(
                            icon = if (showPass) Icons.EyeOff else Icons.Eye,
                            label = if (showPass) "Esconder senha" else "Mostrar senha",
                            size = 44.dp,
                            tint = palette.soft,
                            fill = Color.Transparent,
                        ) { showPass = !showPass }
                    },
                ) { pass = it; error = null }
                AnimatedVisibility(error != null) {
                    Text(
                        error.orEmpty(),
                        Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        color = palette.error,
                        style = Type.body,
                    )
                }
                Spacer(Modifier.height(24.dp))
                Box(contentAlignment = Alignment.Center) {
                    PrimaryButton(
                        text = if (loading) "" else "Entrar",
                        modifier = Modifier.fillMaxWidth().semantics { if (loading) contentDescription = "Entrando" },
                        enabled = !loading,
                        onClick = ::submit,
                    )
                    if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = palette.onAccent, strokeWidth = 2.5.dp)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "Seus dados ficam cifrados neste aparelho e só vão para o servidor que você digitou.",
                    color = palette.soft,
                    style = Type.small,
                )
            }
        }
    }
}

private fun typing(type: KeyboardType, action: ImeAction) =
    KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = type, imeAction = action)

@Composable
fun Field(
    label: String,
    hint: String,
    value: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onNext: () -> Unit = {},
    hidden: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    val colors = palette
    var focused by remember { mutableStateOf(false) }
    val line by animateColorAsState(if (focused) colors.accentLight else Color.White.copy(alpha = 0.10f), label = "borda")
    val shape = RoundedCornerShape(16.dp)
    Column(modifier) {
        Text(label, Modifier.padding(start = 2.dp, bottom = 7.dp), color = colors.soft, style = Type.label)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(shape)
                .background(colors.surface.copy(alpha = 0.78f))
                .border(1.5.dp, line, shape)
                .padding(start = 17.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 15.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = label },
                textStyle = Type.body.copy(color = colors.text),
                singleLine = true,
                cursorBrush = SolidColor(colors.accentLight),
                keyboardOptions = keyboard,
                keyboardActions = KeyboardActions { onNext() },
                visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && hint.isNotEmpty()) Text(hint, color = colors.soft.copy(alpha = 0.6f), style = Type.body)
                        inner()
                    }
                },
            )
            trailing?.invoke()
        }
    }
}
