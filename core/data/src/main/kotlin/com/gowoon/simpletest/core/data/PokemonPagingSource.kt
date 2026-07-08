package com.gowoon.simpletest.core.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.gowoon.simpletest.core.data.mapper.toListItem
import com.gowoon.simpletest.core.model.PokemonListItem
import com.gowoon.simpletest.core.network.PokeApiService

class PokemonPagingSource(
    private val api: PokeApiService,
) : PagingSource<Int, PokemonListItem>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, PokemonListItem> {
        val offset = params.key ?: 0
        val limit = params.loadSize
        return try {
            val response = api.getPokemonList(limit = limit, offset = offset)
            val items = response.results.map { it.toListItem() }
            LoadResult.Page(
                data = items,
                prevKey = if (offset == 0) null else (offset - limit).coerceAtLeast(0),
                nextKey = if (response.next == null) null else offset + limit,
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, PokemonListItem>): Int? {
        val anchor = state.anchorPosition ?: return null
        return state.closestPageToPosition(anchor)?.prevKey?.plus(state.config.pageSize)
            ?: state.closestPageToPosition(anchor)?.nextKey?.minus(state.config.pageSize)
    }
}
