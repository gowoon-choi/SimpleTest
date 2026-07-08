package com.gowoon.simpletest.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.gowoon.simpletest.core.data.repository.FavoriteRepository
import com.gowoon.simpletest.core.data.repository.PokemonRepository
import com.gowoon.simpletest.ui.detail.util.DetailUiState
import com.gowoon.simpletest.ui.navigation.DetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val pokemonRepository: PokemonRepository,
    private val favoriteRepository: FavoriteRepository,
) : ViewModel() {

    private val pokemonId: Int = savedStateHandle.toRoute<DetailRoute>().pokemonId
    private val retryTrigger = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DetailUiState> = retryTrigger
        .flatMapLatest {
            val detailFlow = flow { emit(Result.success(pokemonRepository.getDetail(pokemonId))) }
                .catch { emit(Result.failure(it)) }
            combine(detailFlow, favoriteRepository.isFavorite(pokemonId)) { result, isFavorite ->
                result.fold(
                    onSuccess = { detail -> DetailUiState.Success(detail, isFavorite) },
                    onFailure = { DetailUiState.Error },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    fun retry() {
        retryTrigger.tryEmit(Unit)
    }

    fun toggleFavorite() {
        val detail = (uiState.value as? DetailUiState.Success)?.detail ?: return
        viewModelScope.launch {
            favoriteRepository.toggle(detail.id, detail.name, detail.imageUrl)
        }
    }
}
