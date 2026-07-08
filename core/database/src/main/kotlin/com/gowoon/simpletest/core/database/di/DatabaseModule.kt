package com.gowoon.simpletest.core.database.di

import android.content.Context
import androidx.room.Room
import com.gowoon.simpletest.core.database.FavoriteDao
import com.gowoon.simpletest.core.database.SimpleTestDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SimpleTestDatabase =
        Room.databaseBuilder(context, SimpleTestDatabase::class.java, "simpletest.db").build()

    @Provides
    fun provideFavoriteDao(db: SimpleTestDatabase): FavoriteDao = db.favoriteDao()
}
