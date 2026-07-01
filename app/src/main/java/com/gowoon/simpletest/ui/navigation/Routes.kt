package com.gowoon.simpletest.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object ListRoute

@Serializable
object FavoritesRoute

@Serializable
data class DetailRoute(val pokemonId: Int)
