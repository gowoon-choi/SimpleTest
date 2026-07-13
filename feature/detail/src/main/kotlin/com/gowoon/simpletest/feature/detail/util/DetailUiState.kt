package com.gowoon.simpletest.feature.detail.util

import com.gowoon.simpletest.core.model.PokemonDetail

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Success(val detail: PokemonDetail, val isFavorite: Boolean) : DetailUiState
    data object Error : DetailUiState
}