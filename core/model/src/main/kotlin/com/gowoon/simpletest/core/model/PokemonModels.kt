package com.gowoon.simpletest.core.model

data class PokemonListItem(
    val id: Int,
    val name: String,
    val imageUrl: String,
)

data class PokemonDetail(
    val id: Int,
    val name: String,
    val imageUrl: String,
    val types: List<String>,
    val height: Int,
    val weight: Int,
    val stats: List<StatItem>,
)

data class StatItem(val name: String, val value: Int)

data class FavoriteItem(
    val id: Int,
    val name: String,
    val imageUrl: String,
)
