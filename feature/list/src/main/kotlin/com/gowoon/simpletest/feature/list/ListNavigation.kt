package com.gowoon.simpletest.feature.list

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
object ListRoute

fun NavGraphBuilder.listScreen(onPokemonClick: (Int) -> Unit) {
    composable<ListRoute> {
        ListScreen(onPokemonClick = onPokemonClick)
    }
}
