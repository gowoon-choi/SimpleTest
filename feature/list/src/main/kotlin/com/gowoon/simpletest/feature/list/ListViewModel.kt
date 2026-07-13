package com.gowoon.simpletest.feature.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.gowoon.simpletest.core.data.repository.FavoriteRepository
import com.gowoon.simpletest.core.data.repository.PokemonRepository
import com.gowoon.simpletest.core.model.PokemonListItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ListViewModel @Inject constructor(
    pokemonRepository: PokemonRepository,
    private val favoriteRepository: FavoriteRepository,
) : ViewModel() {

    val pagingData = pokemonRepository.pagingData().cachedIn(viewModelScope)

    val favoriteIds: StateFlow<Set<Int>> = favoriteRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun toggleFavorite(item: PokemonListItem) {
        viewModelScope.launch {
            favoriteRepository.toggle(item.id, item.name, item.imageUrl)
        }
    }
}
