package com.gowoon.simpletest.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PokemonListResponseDto(
    val count: Int,
    val next: String?,
    val results: List<PokemonListResultDto>,
)

@Serializable
data class PokemonListResultDto(
    val name: String,
    val url: String,
)

@Serializable
data class PokemonDetailDto(
    val id: Int,
    val name: String,
    val height: Int,
    val weight: Int,
    val types: List<TypeSlotDto>,
    val stats: List<StatSlotDto>,
)

@Serializable
data class TypeSlotDto(val type: NamedResourceDto)

@Serializable
data class StatSlotDto(
    @SerialName("base_stat") val baseStat: Int,
    val stat: NamedResourceDto,
)

@Serializable
data class NamedResourceDto(val name: String)
