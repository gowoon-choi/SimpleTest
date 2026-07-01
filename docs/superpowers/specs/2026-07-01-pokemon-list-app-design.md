# SimpleTest — 포켓몬 리스트 앱 설계

작성일: 2026-07-01

## 1. 개요

PokeAPI(`https://pokeapi.co/api/v2`)를 사용해 포켓몬 **리스트 → 상세**를 보여주고, **좋아요(북마크)**를 로컬에 저장하는 단일 모듈 Android 앱. 과제 규모에 맞춰 멀티모듈/도메인 레이어 없이 단순하게 구성하되, 2026년 기준 최신 패턴(StateFlow + UDF, Type-safe Navigation, Coil 3, Paging 3, kotlinx.serialization)을 적용한다. 코드 스타일은 [android/sunflower](https://github.com/android/sunflower)의 단일 모듈 + MVVM + Repository 구조를 참고한다.

## 2. 요구사항 (확정)

### 필수 화면 (3)
- **리스트**: 포켓몬 목록
- **좋아요**: 좋아요 누른 포켓몬 목록
- **상세**: 항목 선택 시 상세 정보

### 리스트 항목
- 필수: **이름, 이미지, 좋아요 토글**
- 그 외(타입 등)는 옵셔널

### 상세 화면
- 필수 항목 명세 없음. 이름, 이미지, 설명(타입/키/몸무게/능력치), 좋아요 상태로 구성
- `/pokemon/{id}` **단일 호출**만 사용 (species 도감 설명은 미사용)

### 좋아요 (북마크 성격)
- 리스트 / 상세 / 좋아요 **세 화면 모두에서 토글 가능**
- 변경 사항이 **모든 화면에 실시간 공유**되어야 함
- 좋아요 화면은 **최근 누른 순(내림차순)** 정렬

### 기타
- 페이징: 필수 아님이나 **포함**한다 (네트워크 전용 Paging 3)
- 테스트: 이번 범위에서 **제외** (추후 요청 시 추가)
- 하단 탭 2개(리스트 / 좋아요), 상세는 push 진입

## 3. 기술 스택

- UI: Jetpack Compose, **상세 화면만 XML** (`androidx.compose.ui:ui-viewbinding`의 `AndroidViewBinding`으로 interop)
- DI: Hilt 2.60 (AGP 9 호환)
- 네트워크: Retrofit 3.0.0 + kotlinx.serialization 컨버터 + OkHttp(logging)
- 로컬: Room 2.8.4 (좋아요 저장, 단일 소스)
- 이미지: Coil 3 (Compose `AsyncImage` + XML `ImageView.load`)
- 페이징: Paging 3 (PagingSource, 네트워크 전용)
- 비동기: Coroutines + Flow / StateFlow
- 네비게이션: Navigation Compose (Type-safe route)

## 4. 아키텍처

MVVM + Repository (도메인/UseCase 레이어 없음).

```
UI (Compose / XML)  ──>  ViewModel (StateFlow<UiState>)  ──>  Repository
                                                              ├─ Remote (Retrofit, PokeAPI)
                                                              └─ Local  (Room, 좋아요)
```

단방향 데이터 흐름(UDF): ViewModel은 immutable UiState만 노출, UI 이벤트는 콜백으로 ViewModel에 전달.

## 5. 네비게이션 (Type-safe)

```kotlin
@Serializable data object ListRoute
@Serializable data object FavoritesRoute
@Serializable data class DetailRoute(val pokemonId: Int)
```

- 하단 탭: `ListRoute`, `FavoritesRoute`
- `DetailRoute(pokemonId)`: 리스트/좋아요 양쪽에서 진입, 상세에선 하단바 숨김
- 인자는 문자열 파싱 없이 `backStackEntry.toRoute<DetailRoute>()`로 타입 안전하게 수신

## 6. 데이터 레이어

### Remote — `PokeApiService`
- `getPokemonList(limit, offset): PokemonListResponse` — `{ count, next, results: [{name, url}] }`
- `getPokemonDetail(id): PokemonDetailDto` — id, name, types, height, weight, stats, sprites
- 리스트 이미지는 상세 호출 없이 **id로 official-artwork URL 조합**:
  `https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/{id}.png`
  (id는 results의 `url` 끝에서 파싱)

### Local — Room
```kotlin
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val imageUrl: String,
    val likedAt: Long,   // System.currentTimeMillis(), 최근순 정렬용
)
```

`FavoriteDao`
```kotlin
@Query("SELECT * FROM favorites ORDER BY likedAt DESC")
fun observeFavorites(): Flow<List<FavoriteEntity>>

@Query("SELECT id FROM favorites")
fun observeFavoriteIds(): Flow<List<Int>>

@Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE id = :id)")
fun isFavorite(id: Int): Flow<Boolean>

@Upsert suspend fun upsert(entity: FavoriteEntity)
@Query("DELETE FROM favorites WHERE id = :id") suspend fun deleteById(id: Int)
```

### Repository
- `PokemonRepository`
  - `pagingData(): Flow<PagingData<PokemonListItem>>` (Pager + `PokemonPagingSource`)
  - `getDetail(id: Int): PokemonDetail`
- `FavoriteRepository`
  - `observeFavorites(): Flow<List<FavoriteItem>>`
  - `observeFavoriteIds(): Flow<Set<Int>>`
  - `isFavorite(id: Int): Flow<Boolean>`
  - `toggle(item: Favoritable)` — 있으면 delete, 없으면 upsert(likedAt = now)

### Paging
`PokemonPagingSource`: key=offset, `limit` 페이지 크기. `results`를 `PokemonListItem(id, name, imageUrl)`로 매핑(id는 url 파싱, imageUrl은 조합).

## 7. 좋아요 동기화 (핵심 설계)

**Room을 단일 소스로 두고 모든 화면이 Room Flow를 관찰** → 어느 화면에서 토글하든 자동 반영.

- **리스트**: `pagingData` + `favoriteIds: StateFlow<Set<Int>>`를 따로 노출. 아이템은 `id in favoriteIds`로 하트 상태 결정. 토글 → `FavoriteRepository.toggle(item)`
- **상세**: `isFavorite(id)` Flow 관찰
- **좋아요**: `observeFavorites()` Flow (likedAt DESC)

토글 저장에 필요한 name·imageUrl은 리스트 아이템/상세가 이미 보유 → 그대로 Entity에 저장하므로 좋아요 화면은 **네트워크 재호출 없이** 표시 가능.

## 8. 화면별 UiState

- **리스트**: `pagingData: Flow<PagingData<PokemonListItem>>`, `favoriteIds: StateFlow<Set<Int>>`. 로딩/에러는 `LazyColumn`의 `LoadState`(refresh/append)로 처리 + 재시도.
- **상세**:
  ```kotlin
  sealed interface DetailUiState {
      data object Loading : DetailUiState
      data class Success(val detail: PokemonDetail, val isFavorite: Boolean) : DetailUiState
      data class Error(val message: String) : DetailUiState
  }
  ```
  `combine(detail 1회 fetch, isFavorite Flow)`로 합성.
- **좋아요**: `data class FavoritesUiState(val items: List<FavoriteItem>)` — 빈 상태 UI 포함.

## 9. 상세 화면 (Compose ↔ XML interop)

`DetailScreen`(Composable) 내부에서:
```kotlin
AndroidViewBinding(DetailContentBinding::inflate) {
    // this == DetailContentBinding (detail_content.xml)
    imageView.load(state.imageUrl)   // Coil ImageView 확장
    nameText.text = state.name
    // id(#), types, height, weight, stats 바인딩
    favoriteButton.setOnClickListener { onToggleFavorite() }
}
```
`build.gradle`에 `viewBinding = true`, `compose = true` 둘 다 활성화(완료).

## 10. 에러 / 로딩 처리

- 리스트: Paging `LoadState`로 로딩 스피너(refresh/append) + 에러 시 재시도 버튼
- 상세: `Loading` / `Error(+retry)` 상태 표시
- 네트워크/HTTP 예외는 Repository에서 catch해 사용자 메시지로 매핑

## 11. DI (Hilt 모듈)

- `NetworkModule`: OkHttp(logging interceptor), Retrofit(kotlinx.serialization), `PokeApiService`
- `DatabaseModule`: Room Database, `FavoriteDao`
- `RepositoryModule`: `PokemonRepository`, `FavoriteRepository` 바인딩

## 12. 패키지 구조

```
com.gowoon.simpletest/
├── data/
│   ├── remote/      (PokeApiService, dto, PokemonPagingSource)
│   ├── local/       (FavoriteEntity, FavoriteDao, SimpleTestDatabase)
│   ├── repository/  (PokemonRepository, FavoriteRepository 구현)
│   └── mapper/      (DTO ↔ model 매핑)
├── model/           (PokemonListItem, PokemonDetail, FavoriteItem)
├── ui/
│   ├── list/        (ListScreen, ListViewModel)
│   ├── detail/      (DetailScreen + detail_content.xml, DetailViewModel)
│   ├── favorites/   (FavoritesScreen, FavoritesViewModel)
│   ├── navigation/  (route 정의, NavHost, 하단 탭)
│   └── components/  (공용 Composable: 하트 버튼, 로딩/에러/빈상태)
└── di/              (NetworkModule, DatabaseModule, RepositoryModule)
```

## 13. 리소스 정리

프로젝트 생성 시 Navigation 템플릿으로 만들어져 들어온 미사용 리소스를 제거한다.
- 미사용 드로어블(예: `ic_account_box`) 및 탭에 쓰지 않는 리소스 제거
- 하단 탭은 `ic_home`(리스트), `ic_favorite`(좋아요) 사용 (또는 Material 아이콘으로 대체)
- 구현 중 실제 사용 여부 확인 후 정리

## 14. 범위 밖 (YAGNI)

- 도메인/UseCase 레이어
- 멀티모듈, convention plugin
- 리스트 오프라인 캐싱(RemoteMediator)
- species 도감 설명, 검색, 정렬 옵션
- 테스트 코드 (추후 요청 시 추가)
