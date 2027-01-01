@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.jwflix.mobile.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jwflix.mobile.AppGraph
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.Episode
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.Title
import com.jwflix.mobile.player.Playable
import com.jwflix.mobile.player.PlayerActivity
import com.jwflix.mobile.ui.components.LocalNavScope
import com.jwflix.mobile.ui.components.LocalSharedScope
import com.jwflix.mobile.ui.components.pressable
import com.jwflix.mobile.ui.screens.BrowseScreen
import com.jwflix.mobile.ui.screens.DetailScreen
import com.jwflix.mobile.ui.screens.HomeScreen
import com.jwflix.mobile.ui.screens.LibraryScreen
import com.jwflix.mobile.ui.screens.LiveScreen
import com.jwflix.mobile.ui.screens.LoginScreen
import com.jwflix.mobile.ui.screens.RowsScreen
import com.jwflix.mobile.ui.screens.SearchScreen
import com.jwflix.mobile.ui.screens.SettingsScreen
import com.jwflix.mobile.ui.theme.AmbientBackground
import com.jwflix.mobile.ui.theme.AmbientState
import com.jwflix.mobile.ui.theme.Icons
import com.jwflix.mobile.ui.theme.JWFlixTheme
import com.jwflix.mobile.ui.theme.LocalAmbient
import com.jwflix.mobile.ui.theme.Type
import com.jwflix.mobile.ui.theme.palette

@Composable
fun Root(graph: AppGraph) {
    val theme by graph.settings.theme.collectAsStateWithLifecycle()
    val session by graph.session.collectAsStateWithLifecycle()
    val ambient = remember { AmbientState() }
    JWFlixTheme(theme) {
        CompositionLocalProvider(LocalAmbient provides ambient) {
            AmbientBackground(ambient) {
                AnimatedContent(
                    targetState = session,
                    transitionSpec = {
                        (fadeIn(tween(500, 150)) + scaleIn(tween(600, 100, FastOutSlowInEasing), 0.94f)) togetherWith
                            (fadeOut(tween(300)) + scaleOut(tween(400), 1.06f))
                    },
                    label = "conta",
                ) { current ->
                    if (current == null) LoginScreen(graph) else Main(graph, current)
                }
            }
        }
    }
}

/** O que as telas podem pedir para a navegação. */
class Navigator(
    private val nav: NavHostController,
    private val graph: AppGraph,
    private val session: Session,
    private val startPlayer: () -> Unit,
) {
    fun back() {
        nav.popBackStack()
    }

    fun tab(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun go(route: String) = nav.navigate(route) { launchSingleTop = true }

    fun browse(kind: Kind, category: String?) = go("browse/${kind.key}?category=${category.orEmpty()}")

    /** Filmes e séries abrem a página; canal já toca, com a lista de onde ele veio para trocar de canal. */
    fun open(title: Title, origin: String, channels: List<Title> = listOf(title)) {
        if (title.kind == Kind.LIVE) playChannel(title, channels)
        else go("detail/${title.kind.key}/${title.id}/$origin")
    }

    fun playChannel(title: Title, channels: List<Title>) {
        val list = channels.ifEmpty { listOf(title) }
        play(list.map { Playable(it) }, list.indexOfFirst { it.key == title.key })
    }

    fun playMovie(title: Title) = play(listOf(Playable(title)), 0)

    fun playEpisode(series: Title, episodes: List<Episode>, episode: Episode) =
        play(episodes.map { Playable(series, it) }, episodes.indexOfFirst { it.id == episode.id })

    private fun play(items: List<Playable>, index: Int) {
        graph.queue.set(items, index)
        startPlayer()
    }
}

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Início", Icons.Home),
    Tab("live", "TV", Icons.Tv),
    Tab("movies", "Filmes", Icons.Movie),
    Tab("series", "Séries", Icons.Series),
    Tab("search", "Busca", Icons.Search),
)

@Composable
private fun Main(graph: AppGraph, session: Session) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val navigator = remember(nav, session) {
        Navigator(nav, graph, session) { context.startActivity(PlayerActivity.intent(context)) }
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val onTab = tabs.any { it.route == route }

    Box(Modifier.fillMaxSize()) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSharedScope provides this) {
                NavHost(
                    navController = nav,
                    startDestination = "home",
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { fadeIn(tween(320)) + scaleIn(tween(360, easing = FastOutSlowInEasing), 0.97f) },
                    exitTransition = { fadeOut(tween(200)) },
                    popEnterTransition = { fadeIn(tween(320)) },
                    popExitTransition = { fadeOut(tween(220)) + scaleOut(tween(300, easing = FastOutSlowInEasing), 0.96f) },
                ) {
                    screen("home") { HomeScreen(session, navigator) }
                    screen("live") { LiveScreen(session, navigator) }
                    screen("movies") { BrowseScreen(session, navigator, Kind.MOVIE, null, isTab = true) }
                    screen("series") { BrowseScreen(session, navigator, Kind.SERIES, null, isTab = true) }
                    screen("search") { SearchScreen(session, navigator) }
                    screen("library") { LibraryScreen(session, navigator) }
                    screen("settings") { SettingsScreen(graph, session, navigator) }
                    screen("rows") { RowsScreen(session, navigator) }
                    composable(
                        "browse/{kind}?category={category}",
                        arguments = listOf(
                            navArgument("kind") { type = NavType.StringType },
                            navArgument("category") { type = NavType.StringType; defaultValue = "" },
                        ),
                    ) { item ->
                        CompositionLocalProvider(LocalNavScope provides this) {
                            val kind = Kind.of(item.text("kind")) ?: Kind.MOVIE
                            val category = item.text("category")?.ifEmpty { null }
                            if (kind == Kind.LIVE) LiveScreen(session, navigator, category, isTab = false)
                            else BrowseScreen(session, navigator, kind, category, isTab = false)
                        }
                    }
                    composable(
                        "detail/{kind}/{id}/{origin}",
                        arguments = listOf(
                            navArgument("kind") { type = NavType.StringType },
                            navArgument("id") { type = NavType.IntType },
                            navArgument("origin") { type = NavType.StringType },
                        ),
                    ) { item ->
                        CompositionLocalProvider(LocalNavScope provides this) {
                            DetailScreen(
                                session = session,
                                navigator = navigator,
                                kind = Kind.of(item.text("kind")) ?: Kind.MOVIE,
                                id = item.arguments?.getInt("id") ?: 0,
                                origin = item.text("origin").orEmpty(),
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = onTab,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) { it } + fadeIn(),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
        ) {
            BottomBar(route, navigator::tab)
        }
    }
}

private fun NavBackStackEntry.text(name: String): String? = arguments?.getString(name)

private fun NavGraphBuilder.screen(route: String, content: @Composable () -> Unit) {
    composable(route) { CompositionLocalProvider(LocalNavScope provides this) { content() } }
}

/** Barra flutuante. O destaque desliza até a aba tocada. */
@Composable
private fun BottomBar(route: String?, onSelect: (String) -> Unit) {
    val colors = palette
    val current = tabs.indexOfFirst { it.route == route }.coerceAtLeast(0)
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, colors.background.copy(alpha = 0.92f))))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .height(66.dp)
                .clip(CircleShape)
                .background(colors.surfaceHigh.copy(alpha = 0.94f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                .padding(5.dp),
        ) {
            val slot = maxWidth / tabs.size
            val x by animateDpAsState(slot * current, spring(dampingRatio = 0.72f, stiffness = 420f), label = "aba")
            Box(
                Modifier
                    .offset(x = x)
                    .width(slot)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .background(colors.accent),
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, tab ->
                    val tint = if (index == current) colors.onAccent else colors.soft
                    Column(
                        Modifier.width(slot).fillMaxHeight().pressable(depth = 0.9f) { onSelect(tab.route) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(tab.icon, null, Modifier.size(22.dp), tint)
                        Text(tab.label, Modifier.padding(top = 2.dp), color = tint, style = Type.tiny, maxLines = 1)
                    }
                }
            }
        }
    }
}
