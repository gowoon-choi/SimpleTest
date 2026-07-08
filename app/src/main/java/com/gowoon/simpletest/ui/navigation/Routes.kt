package com.gowoon.simpletest.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object ListRoute

@Serializable
data class DetailRoute(val pokemonId: Int)
