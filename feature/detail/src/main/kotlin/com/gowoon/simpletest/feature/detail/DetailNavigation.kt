package com.gowoon.simpletest.feature.detail

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data class DetailRoute(val pokemonId: Int)

fun NavGraphBuilder.detailScreen(onBack: () -> Unit) {
    composable<DetailRoute> {
        DetailScreen(onBack = onBack)
    }
}
