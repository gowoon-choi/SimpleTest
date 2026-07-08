package com.gowoon.simpletest.core.data.repository

import com.gowoon.simpletest.core.database.FavoriteDao
import com.gowoon.simpletest.core.database.FavoriteEntity
import com.gowoon.simpletest.core.data.mapper.toFavoriteItem
import com.gowoon.simpletest.core.model.FavoriteItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FavoriteRepository @Inject constructor(
    private val dao: FavoriteDao,
) {
    fun observeFavorites(): Flow<List<FavoriteItem>> =
        dao.observeFavorites().map { list -> list.map { it.toFavoriteItem() } }

    fun observeFavoriteIds(): Flow<Set<Int>> =
        dao.observeFavoriteIds().map { it.toSet() }

    fun isFavorite(id: Int): Flow<Boolean> = dao.isFavorite(id)

    suspend fun toggle(id: Int, name: String, imageUrl: String) {
        if (dao.isFavoriteOnce(id)) {
            dao.deleteById(id)
        } else {
            dao.upsert(
                FavoriteEntity(
                    id = id,
                    name = name,
                    imageUrl = imageUrl,
                    likedAt = System.currentTimeMillis(),
                ),
            )
        }
    }
}
