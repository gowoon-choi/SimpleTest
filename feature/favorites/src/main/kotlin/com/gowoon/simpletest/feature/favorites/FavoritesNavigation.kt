package com.gowoon.simpletest.feature.favorites

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
object FavoritesRoute

fun NavGraphBuilder.favoritesScreen(onPokemonClick: (Int) -> Unit) {
    composable<FavoritesRoute> {
        FavoritesScreen(onPokemonClick = onPokemonClick)
    }
}
