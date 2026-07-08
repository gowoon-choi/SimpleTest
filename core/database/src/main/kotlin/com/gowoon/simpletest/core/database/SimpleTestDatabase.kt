package com.gowoon.simpletest.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [FavoriteEntity::class], version = 1, exportSchema = false)
abstract class SimpleTestDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
}
