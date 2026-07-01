# 포켓몬 리스트 앱 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** PokeAPI 기반으로 포켓몬 리스트·상세를 보여주고 좋아요(북마크)를 로컬에 저장하는 단일 모듈 Android 앱을 구현한다.

**Architecture:** 단일 모듈 MVVM + Repository (도메인 레이어 없음). Compose UI(상세만 XML interop), Hilt DI, Room을 좋아요 단일 소스로 두고 모든 화면이 Flow로 관찰해 실시간 동기화. 리스트는 네트워크 전용 Paging 3.

**Tech Stack:** Kotlin, Jetpack Compose, AndroidViewBinding(상세 XML), Hilt 2.60, Retrofit 3.0.0 + kotlinx.serialization, OkHttp, Room 2.8.4, Coil 3, Paging 3, Navigation Compose(type-safe), Coroutines/Flow.

## Global Constraints

- **테스트 코드 없음** — 각 태스크는 단위 테스트 대신 `./gradlew :app:assembleDebug` 빌드 성공으로 검증한다.
- **커밋은 마지막 태스크(Task 10)에서 단 한 번만** 수행한다. 중간 태스크는 커밋하지 않는다.
- **도메인/UseCase 레이어 없음**, 멀티모듈 없음 (YAGNI).
- 패키지 루트: `com.gowoon.simpletest`
- 이미지 URL은 항상 id로 조합: `https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/{id}.png`
- 좋아요는 리스트/상세/좋아요 세 화면에서 토글 가능하고 Room Flow로 모든 화면에 동기화된다. 좋아요 목록은 `likedAt DESC` 정렬.
- 빌드 검증 명령: `./gradlew :app:assembleDebug` (Gradle 9.4.1, AGP 9.2.1, Hilt 2.60).

---

## File Structure

```
com.gowoon.simpletest/
├── SimpleTestApplication.kt      (@HiltAndroidApp)
├── MainActivity.kt               (@AndroidEntryPoint, NavHost 호스팅)
├── data/
│   ├── remote/
│   │   ├── PokeApiService.kt
│   │   ├── dto/PokemonDto.kt     (List/Detail DTO)
│   │   └── PokemonPagingSource.kt
│   ├── local/
│   │   ├── FavoriteEntity.kt
│   │   ├── FavoriteDao.kt
│   │   └── SimpleTestDatabase.kt
│   ├── repository/
│   │   ├── PokemonRepository.kt
│   │   └── FavoriteRepository.kt
│   └── mapper/PokemonMapper.kt
├── model/PokemonModels.kt        (PokemonListItem, PokemonDetail, StatItem, FavoriteItem)
├── ui/
│   ├── navigation/
│   │   ├── Routes.kt
│   │   └── SimpleTestNavHost.kt
│   ├── list/         (ListScreen.kt, ListViewModel.kt)
│   ├── detail/       (DetailScreen.kt, DetailViewModel.kt) + res/layout/detail_content.xml
│   ├── favorites/    (FavoritesScreen.kt, FavoritesViewModel.kt)
│   └── components/StateViews.kt  (Loading/Error/Empty 공용)
└── di/
    ├── NetworkModule.kt
    ├── DatabaseModule.kt
    └── RepositoryModule.kt
```

---

## Task 1: Hilt 부트스트랩 + Manifest + 리소스 정리

**Files:**
- Modify: `app/src/main/java/com/gowoon/simpletest/SimpleTestApplication.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/gowoon/simpletest/MainActivity.kt`
- Delete: `app/src/main/res/drawable/ic_account_box.xml` (미사용)

**Interfaces:**
- Produces: `@HiltAndroidApp` Application, `@AndroidEntryPoint` MainActivity, INTERNET 권한. 이후 모든 Hilt 주입의 전제.

- [ ] **Step 1: Application을 Hilt 진입점으로 변경**

`SimpleTestApplication.kt`:
```kotlin
package com.gowoon.simpletest

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SimpleTestApplication : Application()
```

- [ ] **Step 2: Manifest에 Application 등록 + INTERNET 권한 추가**

`AndroidManifest.xml` — `<manifest>` 하위에 권한 추가, `<application>`에 `android:name` 추가:
```xml
<uses-permission android:name="android.permission.INTERNET" />

<application
    android:name=".SimpleTestApplication"
    android:allowBackup="true"
    ... (기존 속성 유지) >
```

- [ ] **Step 3: MainActivity에 @AndroidEntryPoint 부여, 빈 SimpleTestApp 정리**

`MainActivity.kt` 상단에 `@AndroidEntryPoint` 추가하고, 기존 import 중 미사용(NavigationSuiteScaffold, painterResource 등) 제거. 본문은 Task 6에서 NavHost로 채우므로 지금은 최소 형태:
```kotlin
package com.gowoon.simpletest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import com.gowoon.simpletest.ui.theme.SimpleTestTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SimpleTestTheme {
                SimpleTestApp()
            }
        }
    }
}

@Composable
fun SimpleTestApp() {
    // Task 6에서 SimpleTestNavHost()로 교체
}
```

- [ ] **Step 4: 미사용 드로어블 삭제**

`ic_account_box.xml` 삭제. (`ic_home`, `ic_favorite`는 하단 탭에서 사용 예정이므로 유지)

- [ ] **Step 5: 빌드 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL (Hilt 코드 생성 동작 확인 — 이전 `BaseExtension` 에러가 사라졌는지 확인)

---

## Task 2: 네트워크 레이어 (DTO, API, NetworkModule)

**Files:**
- Create: `app/src/main/java/com/gowoon/simpletest/data/remote/dto/PokemonDto.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/data/remote/PokeApiService.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/di/NetworkModule.kt`

**Interfaces:**
- Produces:
  - `PokemonListResponseDto(count: Int, next: String?, results: List<PokemonListResultDto>)`
  - `PokemonListResultDto(name: String, url: String)`
  - `PokemonDetailDto(id: Int, name: String, height: Int, weight: Int, types: List<TypeSlotDto>, stats: List<StatSlotDto>)`
  - `PokeApiService.getPokemonList(limit: Int, offset: Int): PokemonListResponseDto`
  - `PokeApiService.getPokemonDetail(id: Int): PokemonDetailDto`

- [ ] **Step 1: DTO 정의**

`PokemonDto.kt`:
```kotlin
package com.gowoon.simpletest.data.remote.dto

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
```

- [ ] **Step 2: Retrofit API 인터페이스 정의**

`PokeApiService.kt`:
```kotlin
package com.gowoon.simpletest.data.remote

import com.gowoon.simpletest.data.remote.dto.PokemonDetailDto
import com.gowoon.simpletest.data.remote.dto.PokemonListResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface PokeApiService {
    @GET("pokemon")
    suspend fun getPokemonList(
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): PokemonListResponseDto

    @GET("pokemon/{id}")
    suspend fun getPokemonDetail(@Path("id") id: Int): PokemonDetailDto
}
```

- [ ] **Step 3: NetworkModule 정의 (OkHttp + Retrofit + kotlinx.serialization)**

`NetworkModule.kt`:
```kotlin
package com.gowoon.simpletest.di

import com.gowoon.simpletest.data.remote.PokeApiService
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL = "https://pokeapi.co/api/v2/"

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun providePokeApiService(retrofit: Retrofit): PokeApiService =
        retrofit.create(PokeApiService::class.java)
}
```

> 참고: Retrofit 3.0.0의 kotlinx.serialization 컨버터 import 경로는 `com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory` 이다(아티팩트는 `com.squareup.retrofit2:converter-kotlinx-serialization`이지만 패키지는 jakewharton 네임스페이스). 빌드 시 import가 안 잡히면 IDE의 자동완성으로 `asConverterFactory` 확장의 실제 패키지를 확인해 맞춘다.

- [ ] **Step 4: 빌드 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL

---

## Task 3: 로컬 레이어 (Room)

**Files:**
- Create: `app/src/main/java/com/gowoon/simpletest/data/local/FavoriteEntity.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/data/local/FavoriteDao.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/data/local/SimpleTestDatabase.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/di/DatabaseModule.kt`

**Interfaces:**
- Produces:
  - `FavoriteEntity(id: Int, name: String, imageUrl: String, likedAt: Long)`
  - `FavoriteDao`: `observeFavorites(): Flow<List<FavoriteEntity>>`, `observeFavoriteIds(): Flow<List<Int>>`, `isFavorite(id): Flow<Boolean>`, `isFavoriteOnce(id): Boolean`, `upsert(entity)`, `deleteById(id)`
  - DI로 `FavoriteDao` 제공

- [ ] **Step 1: Entity 정의**

`FavoriteEntity.kt`:
```kotlin
package com.gowoon.simpletest.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val imageUrl: String,
    val likedAt: Long,
)
```

- [ ] **Step 2: DAO 정의**

`FavoriteDao.kt`:
```kotlin
package com.gowoon.simpletest.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorites ORDER BY likedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT id FROM favorites")
    fun observeFavoriteIds(): Flow<List<Int>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE id = :id)")
    fun isFavorite(id: Int): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE id = :id)")
    suspend fun isFavoriteOnce(id: Int): Boolean

    @Upsert
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteById(id: Int)
}
```

- [ ] **Step 3: Database 정의**

`SimpleTestDatabase.kt`:
```kotlin
package com.gowoon.simpletest.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [FavoriteEntity::class], version = 1, exportSchema = false)
abstract class SimpleTestDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
}
```

- [ ] **Step 4: DatabaseModule 정의**

`DatabaseModule.kt`:
```kotlin
package com.gowoon.simpletest.di

import android.content.Context
import androidx.room.Room
import com.gowoon.simpletest.data.local.FavoriteDao
import com.gowoon.simpletest.data.local.SimpleTestDatabase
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
```

- [ ] **Step 5: 빌드 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL (Room 컴파일러가 DAO 구현 생성)

---

## Task 4: 모델 + 매퍼

**Files:**
- Create: `app/src/main/java/com/gowoon/simpletest/model/PokemonModels.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/data/mapper/PokemonMapper.kt`

**Interfaces:**
- Consumes: Task 2 DTO, Task 3 `FavoriteEntity`.
- Produces:
  - `PokemonListItem(id: Int, name: String, imageUrl: String)`
  - `PokemonDetail(id: Int, name: String, imageUrl: String, types: List<String>, height: Int, weight: Int, stats: List<StatItem>)`
  - `StatItem(name: String, value: Int)`
  - `FavoriteItem(id: Int, name: String, imageUrl: String)`
  - `officialArtworkUrl(id: Int): String`
  - `pokemonIdFromUrl(url: String): Int`
  - `PokemonListResultDto.toListItem(): PokemonListItem`
  - `PokemonDetailDto.toDetail(): PokemonDetail`
  - `FavoriteEntity.toFavoriteItem(): FavoriteItem`

- [ ] **Step 1: 모델 정의**

`PokemonModels.kt`:
```kotlin
package com.gowoon.simpletest.model

data class PokemonListItem(
    val id: Int,
    val name: String,
    val imageUrl: String,
)

data class PokemonDetail(
    val id: Int,
    val name: String,
    val imageUrl: String,
    val types: List<String>,
    val height: Int,
    val weight: Int,
    val stats: List<StatItem>,
)

data class StatItem(val name: String, val value: Int)

data class FavoriteItem(
    val id: Int,
    val name: String,
    val imageUrl: String,
)
```

- [ ] **Step 2: 매퍼 + URL 유틸 정의**

`PokemonMapper.kt`:
```kotlin
package com.gowoon.simpletest.data.mapper

import com.gowoon.simpletest.data.local.FavoriteEntity
import com.gowoon.simpletest.data.remote.dto.PokemonDetailDto
import com.gowoon.simpletest.data.remote.dto.PokemonListResultDto
import com.gowoon.simpletest.model.FavoriteItem
import com.gowoon.simpletest.model.PokemonDetail
import com.gowoon.simpletest.model.PokemonListItem
import com.gowoon.simpletest.model.StatItem

fun officialArtworkUrl(id: Int): String =
    "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$id.png"

// "https://pokeapi.co/api/v2/pokemon/25/" -> 25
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
```

- [ ] **Step 3: 빌드 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL

---

## Task 5: PagingSource + Repository + RepositoryModule

**Files:**
- Create: `app/src/main/java/com/gowoon/simpletest/data/remote/PokemonPagingSource.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/data/repository/PokemonRepository.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/data/repository/FavoriteRepository.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/di/RepositoryModule.kt`

**Interfaces:**
- Consumes: `PokeApiService`, `FavoriteDao`, 매퍼.
- Produces:
  - `PokemonRepository.pagingData(): Flow<PagingData<PokemonListItem>>`
  - `PokemonRepository.getDetail(id: Int): PokemonDetail`
  - `FavoriteRepository.observeFavorites(): Flow<List<FavoriteItem>>`
  - `FavoriteRepository.observeFavoriteIds(): Flow<Set<Int>>`
  - `FavoriteRepository.isFavorite(id: Int): Flow<Boolean>`
  - `FavoriteRepository.toggle(id: Int, name: String, imageUrl: String)`

- [ ] **Step 1: PagingSource 정의 (offset 기반, 네트워크 전용)**

`PokemonPagingSource.kt`:
```kotlin
package com.gowoon.simpletest.data.remote

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.gowoon.simpletest.data.mapper.toListItem
import com.gowoon.simpletest.model.PokemonListItem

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
```

- [ ] **Step 2: PokemonRepository 정의**

`PokemonRepository.kt`:
```kotlin
package com.gowoon.simpletest.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.gowoon.simpletest.data.mapper.toDetail
import com.gowoon.simpletest.data.remote.PokeApiService
import com.gowoon.simpletest.data.remote.PokemonPagingSource
import com.gowoon.simpletest.model.PokemonDetail
import com.gowoon.simpletest.model.PokemonListItem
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
```

- [ ] **Step 3: FavoriteRepository 정의**

`FavoriteRepository.kt`:
```kotlin
package com.gowoon.simpletest.data.repository

import com.gowoon.simpletest.data.local.FavoriteDao
import com.gowoon.simpletest.data.local.FavoriteEntity
import com.gowoon.simpletest.data.mapper.toFavoriteItem
import com.gowoon.simpletest.model.FavoriteItem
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
```

- [ ] **Step 4: RepositoryModule (생성자 주입이라 별도 바인딩 불필요 — 빈 모듈 생략)**

두 Repository 모두 `@Inject constructor` + `@Singleton`이라 Hilt가 자동 제공한다. 별도 `RepositoryModule`은 만들지 않는다. (File Structure의 RepositoryModule 항목은 제거)

- [ ] **Step 5: 빌드 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL

---

## Task 6: 네비게이션 스켈레톤 (routes, NavHost, 하단 탭, 플레이스홀더 화면)

**Files:**
- Create: `app/src/main/java/com/gowoon/simpletest/ui/navigation/Routes.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/ui/navigation/SimpleTestNavHost.kt`
- Modify: `app/src/main/java/com/gowoon/simpletest/MainActivity.kt` (SimpleTestApp → NavHost 호출)

**Interfaces:**
- Produces:
  - `@Serializable object ListRoute`, `object FavoritesRoute`, `data class DetailRoute(val pokemonId: Int)`
  - `SimpleTestNavHost()` Composable
- Consumes (다음 태스크에서 실제 구현으로 교체): `ListScreen(onPokemonClick)`, `FavoritesScreen(onPokemonClick)`, `DetailScreen(onBack)`.

- [ ] **Step 1: 타입 세이프 route 정의**

`Routes.kt`:
```kotlin
package com.gowoon.simpletest.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object ListRoute

@Serializable
object FavoritesRoute

@Serializable
data class DetailRoute(val pokemonId: Int)
```

- [ ] **Step 2: NavHost + 하단 탭 정의 (상세에선 하단바 숨김)**

`SimpleTestNavHost.kt`:
```kotlin
package com.gowoon.simpletest.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.gowoon.simpletest.R
import com.gowoon.simpletest.ui.detail.DetailScreen
import com.gowoon.simpletest.ui.favorites.FavoritesScreen
import com.gowoon.simpletest.ui.list.ListScreen

private data class TabItem(val route: Any, val label: String, val iconRes: Int)

@Composable
fun SimpleTestNavHost() {
    val navController = rememberNavController()
    val tabs = listOf(
        TabItem(ListRoute, "목록", R.drawable.ic_home),
        TabItem(FavoritesRoute, "좋아요", R.drawable.ic_favorite),
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = tabs.any { tab ->
        currentDestination?.hierarchyHasRoute(tab.route) == true
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = currentDestination?.hierarchyHasRoute(tab.route) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(ListRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(painterResource(tab.iconRes), contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ListRoute,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            composable<ListRoute> {
                ListScreen(
                    onPokemonClick = { id -> navController.navigate(DetailRoute(id)) },
                )
            }
            composable<FavoritesRoute> {
                FavoritesScreen(
                    onPokemonClick = { id -> navController.navigate(DetailRoute(id)) },
                )
            }
            composable<DetailRoute> {
                DetailScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun androidx.navigation.NavDestination.hierarchyHasRoute(route: Any): Boolean =
    hierarchy.any {
        when (route) {
            is ListRoute -> it.hasRoute(ListRoute::class)
            is FavoritesRoute -> it.hasRoute(FavoritesRoute::class)
            else -> false
        }
    }
```

> 참고: `hierarchy`는 `androidx.navigation.NavDestination.Companion.hierarchy`. import가 필요하면 IDE 자동완성으로 추가한다. 탭이 2개뿐이라 selected 판정 로직은 위처럼 단순 유지.

- [ ] **Step 3: 임시 화면 스텁 추가 (다음 태스크에서 실제 구현으로 교체)**

다음 3개 파일을 **임시 스텁**으로 먼저 만들어 NavHost가 컴파일되게 한다. Task 7~9에서 본 구현으로 교체한다.

`ui/list/ListScreen.kt`:
```kotlin
package com.gowoon.simpletest.ui.list

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun ListScreen(onPokemonClick: (Int) -> Unit) {
    Text("List") // Task 7에서 교체
}
```

`ui/favorites/FavoritesScreen.kt`:
```kotlin
package com.gowoon.simpletest.ui.favorites

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun FavoritesScreen(onPokemonClick: (Int) -> Unit) {
    Text("Favorites") // Task 8에서 교체
}
```

`ui/detail/DetailScreen.kt`:
```kotlin
package com.gowoon.simpletest.ui.detail

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun DetailScreen(onBack: () -> Unit) {
    Text("Detail") // Task 9에서 교체
}
```

- [ ] **Step 4: MainActivity에서 NavHost 호출**

`MainActivity.kt`의 `SimpleTestApp()` 본문 교체:
```kotlin
@Composable
fun SimpleTestApp() {
    SimpleTestNavHost()
}
```
(상단에 `import com.gowoon.simpletest.ui.navigation.SimpleTestNavHost` 추가)

- [ ] **Step 5: 빌드 + 실행 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. 에뮬레이터에서 실행 시 하단 탭 2개("목록"/"좋아요")가 보이고 탭 전환되며, 각 화면에 "List"/"Favorites" 텍스트 표시.

---

## Task 7: 리스트 화면 (Paging + 좋아요 토글)

**Files:**
- Create: `app/src/main/java/com/gowoon/simpletest/ui/components/StateViews.kt`
- Modify: `app/src/main/java/com/gowoon/simpletest/ui/list/ListScreen.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/ui/list/ListViewModel.kt`

**Interfaces:**
- Consumes: `PokemonRepository.pagingData()`, `FavoriteRepository.observeFavoriteIds()`/`toggle()`.
- Produces:
  - `ListViewModel.pagingItems`(via `pagingData.cachedIn`), `favoriteIds: StateFlow<Set<Int>>`, `toggleFavorite(item: PokemonListItem)`
  - 공용 `LoadingView()`, `ErrorView(message, onRetry)`, `EmptyView(message)`

- [ ] **Step 1: 공용 상태 뷰 정의**

`StateViews.kt`:
```kotlin
package com.gowoon.simpletest.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LoadingView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { CircularProgressIndicator() }
}

@Composable
fun ErrorView(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message)
        Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) { Text("다시 시도") }
    }
}

@Composable
fun EmptyView(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { Text(message) }
}
```

- [ ] **Step 2: ListViewModel 정의**

`ListViewModel.kt`:
```kotlin
package com.gowoon.simpletest.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.gowoon.simpletest.data.repository.FavoriteRepository
import com.gowoon.simpletest.data.repository.PokemonRepository
import com.gowoon.simpletest.model.PokemonListItem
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
```

- [ ] **Step 3: ListScreen 구현 (LazyColumn + Paging + LoadState + 하트)**

`ListScreen.kt` 전체 교체:
```kotlin
package com.gowoon.simpletest.ui.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import com.gowoon.simpletest.model.PokemonListItem
import com.gowoon.simpletest.ui.components.ErrorView
import com.gowoon.simpletest.ui.components.LoadingView

@Composable
fun ListScreen(
    onPokemonClick: (Int) -> Unit,
    viewModel: ListViewModel = hiltViewModel(),
) {
    val pagingItems = viewModel.pagingData.collectAsLazyPagingItems()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()

    when (val refresh = pagingItems.loadState.refresh) {
        is LoadState.Loading -> LoadingView()
        is LoadState.Error -> ErrorView(
            message = refresh.error.message ?: "불러오기에 실패했어요.",
            onRetry = { pagingItems.retry() },
        )
        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(count = pagingItems.itemCount) { index ->
                val item = pagingItems[index] ?: return@items
                PokemonRow(
                    item = item,
                    isFavorite = item.id in favoriteIds,
                    onClick = { onPokemonClick(item.id) },
                    onToggleFavorite = { viewModel.toggleFavorite(item) },
                )
            }
            if (pagingItems.loadState.append is LoadState.Loading) {
                item { Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { LoadingView(Modifier.size(32.dp)) } }
            }
        }
    }
}

@Composable
private fun PokemonRow(
    item: PokemonListItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.name,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = item.name.replaceFirstChar { it.uppercase() },
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isFavorite) "좋아요 취소" else "좋아요",
                )
            }
        }
    }
}
```

> 참고: `Icons.Filled.Favorite` 사용을 위해 `androidx.compose.material:material-icons-core`가 BOM에 포함돼 있어야 한다. 컴파일 에러 시 catalog에 `androidx-compose-material-icons-extended`(BOM 관리, version 없음)를 추가하고 `implementation`한다. (대안: `R.drawable.ic_favorite` 사용)

- [ ] **Step 4: 빌드 + 실행 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. 실행 시 포켓몬 목록(이미지+이름+하트)이 페이징되며 스크롤되고, 하트 토글이 동작. 스크롤 끝에서 다음 페이지 로딩.

---

## Task 8: 좋아요 화면

**Files:**
- Modify: `app/src/main/java/com/gowoon/simpletest/ui/favorites/FavoritesScreen.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/ui/favorites/FavoritesViewModel.kt`

**Interfaces:**
- Consumes: `FavoriteRepository.observeFavorites()`/`toggle()`.
- Produces: `FavoritesViewModel.uiState: StateFlow<List<FavoriteItem>>`, `toggleFavorite(item: FavoriteItem)`

- [ ] **Step 1: FavoritesViewModel 정의**

`FavoritesViewModel.kt`:
```kotlin
package com.gowoon.simpletest.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gowoon.simpletest.data.repository.FavoriteRepository
import com.gowoon.simpletest.model.FavoriteItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val favoriteRepository: FavoriteRepository,
) : ViewModel() {

    val uiState: StateFlow<List<FavoriteItem>> = favoriteRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleFavorite(item: FavoriteItem) {
        viewModelScope.launch {
            favoriteRepository.toggle(item.id, item.name, item.imageUrl)
        }
    }
}
```

- [ ] **Step 2: FavoritesScreen 구현 (최근순 목록 + 빈 상태)**

`FavoritesScreen.kt` 전체 교체:
```kotlin
package com.gowoon.simpletest.ui.favorites

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gowoon.simpletest.model.FavoriteItem
import com.gowoon.simpletest.ui.components.EmptyView

@Composable
fun FavoritesScreen(
    onPokemonClick: (Int) -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val items by viewModel.uiState.collectAsStateWithLifecycle()

    if (items.isEmpty()) {
        EmptyView(message = "아직 좋아요한 포켓몬이 없어요.")
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(items = items, key = { it.id }) { item ->
                FavoriteRow(
                    item = item,
                    onClick = { onPokemonClick(item.id) },
                    onRemove = { viewModel.toggleFavorite(item) },
                )
            }
        }
    }
}

@Composable
private fun FavoriteRow(
    item: FavoriteItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.name,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = item.name.replaceFirstChar { it.uppercase() },
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Favorite, contentDescription = "좋아요 취소")
            }
        }
    }
}
```

- [ ] **Step 3: 빌드 + 실행 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. 리스트에서 좋아요한 항목이 좋아요 탭에 **최근 누른 순**으로 나타나고, 좋아요 탭에서 하트 해제 시 즉시 사라짐(+ 리스트 탭 하트도 동기화).

---

## Task 9: 상세 화면 (XML interop)

**Files:**
- Create: `app/src/main/res/layout/detail_content.xml`
- Modify: `app/src/main/java/com/gowoon/simpletest/ui/detail/DetailScreen.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/ui/detail/DetailViewModel.kt`
- Create: `app/src/main/java/com/gowoon/simpletest/ui/detail/DetailUiState.kt`

**Interfaces:**
- Consumes: `PokemonRepository.getDetail(id)`, `FavoriteRepository.isFavorite(id)`/`toggle()`, `DetailRoute`.
- Produces:
  - `DetailUiState` (Loading/Success/Error)
  - `DetailViewModel.uiState: StateFlow<DetailUiState>`, `toggleFavorite()`, `retry()`

- [ ] **Step 1: DetailUiState 정의**

`DetailUiState.kt`:
```kotlin
package com.gowoon.simpletest.ui.detail

import com.gowoon.simpletest.model.PokemonDetail

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Success(val detail: PokemonDetail, val isFavorite: Boolean) : DetailUiState
    data class Error(val message: String) : DetailUiState
}
```

- [ ] **Step 2: DetailViewModel 정의 (detail fetch + isFavorite combine + retry)**

`DetailViewModel.kt`:
```kotlin
package com.gowoon.simpletest.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.gowoon.simpletest.data.repository.FavoriteRepository
import com.gowoon.simpletest.data.repository.PokemonRepository
import com.gowoon.simpletest.model.PokemonDetail
import com.gowoon.simpletest.ui.navigation.DetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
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
    private val retryTrigger = MutableStateFlow(0)
    private var loadedDetail: PokemonDetail? = null

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DetailUiState> = retryTrigger
        .flatMapLatest {
            flow {
                emit(Result.success(pokemonRepository.getDetail(pokemonId)))
            }.let { detailFlow ->
                combine(detailFlow, favoriteRepository.isFavorite(pokemonId)) { result, isFav ->
                    result.fold(
                        onSuccess = { detail ->
                            loadedDetail = detail
                            DetailUiState.Success(detail, isFav)
                        },
                        onFailure = { DetailUiState.Error(it.message ?: "불러오기에 실패했어요.") },
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    fun retry() { retryTrigger.value += 1 }

    fun toggleFavorite() {
        val detail = loadedDetail ?: return
        viewModelScope.launch {
            favoriteRepository.toggle(detail.id, detail.name, detail.imageUrl)
        }
    }
}
```

> 참고: detail fetch 실패 시 `flow{}`가 예외를 던지면 combine이 끊긴다. 위 코드는 `Result.success`만 emit하고 예외는 `getDetail` 호출이 던지므로, 안전하게 하려면 `flow { emit(runCatching { pokemonRepository.getDetail(pokemonId) }) }` 형태로 감싼다. 실제 구현에서 `runCatching`으로 교체할 것:
> ```kotlin
> flow { emit(runCatching { pokemonRepository.getDetail(pokemonId) }) }
> ```

- [ ] **Step 3: XML 레이아웃 정의**

`app/src/main/res/layout/detail_content.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<ScrollView xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="vertical"
        android:gravity="center_horizontal"
        android:padding="16dp">

        <ImageView
            android:id="@+id/imageView"
            android:layout_width="200dp"
            android:layout_height="200dp"
            android:contentDescription="@null" />

        <TextView
            android:id="@+id/nameText"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:textSize="24sp"
            android:textStyle="bold"
            android:layout_marginTop="8dp" />

        <TextView
            android:id="@+id/typesText"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginTop="4dp" />

        <TextView
            android:id="@+id/sizeText"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginTop="4dp" />

        <TextView
            android:id="@+id/statsText"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="12dp" />

        <Button
            android:id="@+id/favoriteButton"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginTop="16dp" />

    </LinearLayout>
</ScrollView>
```

- [ ] **Step 4: DetailScreen 구현 (AndroidViewBinding interop + 상태 처리)**

`DetailScreen.kt` 전체 교체:
```kotlin
package com.gowoon.simpletest.ui.detail

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidViewBinding
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.load
import com.gowoon.simpletest.databinding.DetailContentBinding
import com.gowoon.simpletest.ui.components.ErrorView
import com.gowoon.simpletest.ui.components.LoadingView

@Composable
fun DetailScreen(
    onBack: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (val s = state) {
        is DetailUiState.Loading -> LoadingView()
        is DetailUiState.Error -> ErrorView(message = s.message, onRetry = viewModel::retry)
        is DetailUiState.Success -> {
            AndroidViewBinding(
                factory = DetailContentBinding::inflate,
                modifier = Modifier.fillMaxSize(),
            ) {
                val detail = s.detail
                imageView.load(detail.imageUrl)
                nameText.text = "#${detail.id}  ${detail.name.replaceFirstChar { it.uppercase() }}"
                typesText.text = "타입: " + detail.types.joinToString(", ")
                sizeText.text = "키 ${detail.height / 10.0}m · 몸무게 ${detail.weight / 10.0}kg"
                statsText.text = detail.stats.joinToString("\n") { "${it.name}: ${it.value}" }
                favoriteButton.text = if (s.isFavorite) "♥ 좋아요 취소" else "♡ 좋아요"
                favoriteButton.setOnClickListener { viewModel.toggleFavorite() }
            }
        }
    }
}
```

> 참고: `coil3.load`는 Coil 3의 `ImageView.load` 확장. 아티팩트 `io.coil-kt.coil3:coil` 필요(catalog에 `coil` 포함됨). `DetailContentBinding`은 `detail_content.xml`에서 자동 생성되는 ViewBinding 클래스(패키지 `com.gowoon.simpletest.databinding`).

- [ ] **Step 5: 빌드 + 실행 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. 리스트/좋아요에서 항목 클릭 → XML 상세 화면(이미지·이름·타입·키/몸무게·능력치·좋아요 버튼) 표시. 상세에서 좋아요 토글 시 리스트/좋아요 탭과 동기화. 상세 진입 시 하단바 숨김.

---

## Task 10: 마무리 점검 + 단일 커밋

**Files:** (정리 대상 전체)

- [ ] **Step 1: 미사용 리소스/코드 최종 점검**

확인 후 미사용이면 제거: `ic_account_box`(Task 1에서 삭제됨 확인), 템플릿 잔여 Preview/문자열. `strings.xml`의 미사용 항목 정리. `ListScreen`/`FavoritesScreen`/`DetailScreen`에 남은 임시 스텁 import 없는지 확인.

- [ ] **Step 2: 전체 빌드 + 실행 회귀 점검**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. 수동 시나리오 점검:
1. 리스트 페이징·스크롤 동작
2. 리스트/상세/좋아요 어디서 토글해도 세 화면 하트 상태 동기화
3. 좋아요 목록 최근순 정렬
4. 네트워크 끊고 실행 → 리스트/상세 에러 + 재시도 버튼 동작

- [ ] **Step 3: 단일 커밋**

```bash
git add -A
git commit -m "$(cat <<'EOF'
feat: implement Pokémon list, detail, and favorites app

- List screen with network-only Paging 3 and favorite toggle
- Detail screen rendered in XML via AndroidViewBinding interop
- Favorites stored in Room as single source of truth, synced across
  all screens via Flow, sorted by most-recently-liked
- Type-safe Navigation Compose with bottom tabs

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>
EOF
)"
```
Expected: 커밋 1개 생성.

---

## Self-Review (작성자 점검 결과)

- **Spec coverage:** 리스트(Task 7)/좋아요(Task 8)/상세(Task 9), 좋아요 동기화(Room 단일 소스, Task 3/5/7/8/9), 최근순 정렬(Task 3 DAO), 페이징 네트워크 전용(Task 5), XML interop(Task 9), 타입세이프 네비(Task 6), 리소스 정리(Task 1/10), 테스트 제외(전 태스크) — 모두 매핑됨.
- **Placeholder scan:** 임시 스텁(Task 6)은 의도된 단계적 구현이며 Task 7~9에서 실제 코드로 교체됨을 명시. 그 외 TBD/TODO 없음.
- **Type consistency:** `toggle(id, name, imageUrl)`(Task 5)을 List/Favorites/Detail VM이 동일 시그니처로 호출. `PokemonListItem`/`FavoriteItem`/`PokemonDetail` 필드명 태스크 간 일치. `officialArtworkUrl`/`pokemonIdFromUrl` 매퍼에서 정의·사용 일치.
