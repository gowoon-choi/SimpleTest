package com.gowoon.simpletest.core.data.mapper

import com.gowoon.simpletest.core.database.FavoriteEntity
import com.gowoon.simpletest.core.network.dto.PokemonDetailDto
import com.gowoon.simpletest.core.network.dto.PokemonListResultDto
import com.gowoon.simpletest.core.model.FavoriteItem
import com.gowoon.simpletest.core.model.PokemonDetail
import com.gowoon.simpletest.core.model.PokemonListItem
import com.gowoon.simpletest.core.model.StatItem

fun officialArtworkUrl(id: Int): String =
    "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$id.png"

fun pokemonIdFromUrl(url: String): Int =
    url.trimEnd('/').substringAfterLast('/').toInt()

fun PokemonListResultDto.toListItem(): PokemonListItem {
    val id = pokemonIdFromUrl(url)
    return PokemonListItem(id = id, name = name, imageUrl = officialArtworkUrl(id))
}

fun PokemonDetailDto.toDetail(): PokemonDetail = PokemonDetail(
    id = id,
    name = name,
    imageUrl = officialArtworkUrl(id),
    types = types.map { it.type.name },
    height = height,
    weight = weight,
    stats = stats.map { StatItem(name = it.stat.name, value = it.baseStat) },
)

fun FavoriteEntity.toFavoriteItem(): FavoriteItem =
    FavoriteItem(id = id, name = name, imageUrl = imageUrl)
