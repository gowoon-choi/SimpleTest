package com.gowoon.simpletest.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gowoon.simpletest.R
import com.gowoon.simpletest.core.designsystem.R as DesignSystemR
import com.gowoon.simpletest.feature.favorites.FavoritesRoute
import com.gowoon.simpletest.feature.favorites.favoritesScreen
import com.gowoon.simpletest.feature.list.ListRoute
import com.gowoon.simpletest.feature.list.listScreen
import com.gowoon.simpletest.ui.detail.DetailScreen

private data class TopLevelTab(val route: Any, val labelRes: Int, val iconRes: Int)

@Composable
fun SimpleTestNavHost() {
    val navController = rememberNavController()
    val tabs = listOf(
        TopLevelTab(ListRoute, R.string.tab_list, R.drawable.ic_home),
        TopLevelTab(FavoritesRoute, R.string.tab_favorites, DesignSystemR.drawable.ic_favorite),
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = tabs.any { tab ->
        currentDestination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected =
                            currentDestination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    painterResource(tab.iconRes),
                                    contentDescription = stringResource(tab.labelRes),
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ListRoute,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            listScreen(onPokemonClick = { id -> navController.navigate(DetailRoute(id)) })
            favoritesScreen(onPokemonClick = { id -> navController.navigate(DetailRoute(id)) })
            composable<DetailRoute> {
                DetailScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
