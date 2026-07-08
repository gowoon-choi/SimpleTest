package com.gowoon.simpletest.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.gowoon.simpletest.core.data.mapper.toDetail
import com.gowoon.simpletest.core.network.PokeApiService
import com.gowoon.simpletest.core.data.PokemonPagingSource
import com.gowoon.simpletest.core.model.PokemonDetail
import com.gowoon.simpletest.core.model.PokemonListItem
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PokemonRepository @Inject constructor(
    private val api: PokeApiService,
) {
    fun pagingData(): Flow<PagingData<PokemonListItem>> =
        Pager(
            config = PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false),
            pagingSourceFactory = { PokemonPagingSource(api) },
        ).flow

    suspend fun getDetail(id: Int): PokemonDetail = api.getPokemonDetail(id).toDetail()

    companion object {
        private const val PAGE_SIZE = 20
    }
}
