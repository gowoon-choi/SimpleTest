# SimpleTest 모듈화 설계 (NIA 스타일)

- **날짜:** 2026-07-08
- **브랜치:** `feature/modularization`
- **목적:** 학습/포트폴리오. Now in Android 스타일의 멀티모듈 아키텍처, convention plugin, feature/core 경계를 적용해 유지보수성과 아키텍처 이해도를 보여준다.

## 배경 (현재 상태)

단일 `:app` 모듈. 패키지로만 레이어 분리(`data` / `ui` / `di` / `model`).

- 스택: Jetpack Compose, Hilt, Room, Retrofit + kotlinx.serialization, Paging3, Coil, Navigation Compose
- 화면: list / detail / favorites 3개
- `detail`은 `AndroidViewBinding` + **dataBinding**(`<layout>` 레이아웃) 사용
- domain 레이어 없음 — ViewModel이 Repository를 직접 사용
- `Routes.kt`가 모든 route를, `SimpleTestNavHost.kt`가 모든 화면·하단 탭을 조립

## 결정 사항

| 항목 | 결정 |
|------|------|
| 구조 | NIA 스타일 feature + core 하이브리드 |
| domain 레이어 | **생략** — feature가 `:core:data`를 직접 의존 |
| build 설정 | **convention plugin** (`build-logic`) |
| package/namespace | 모듈에 맞춰 package 전면 정렬 |

## 목표 모듈 그래프

```
:app  (MainActivity, Application, NavHost 조립, 하단 탭)
 ├─ :feature:list      (ListScreen, ListViewModel, ListRoute)
 ├─ :feature:detail    (DetailScreen, DetailViewModel, dataBinding 레이아웃)
 ├─ :feature:favorites (FavoritesScreen, FavoritesViewModel)
 └─ :core:designsystem
```

의존 방향 (단방향만 허용):

```
:feature:*  →  :core:data, :core:model, :core:ui, :core:designsystem
:core:ui    →  :core:model, :core:designsystem
:core:data  →  :core:network, :core:database, :core:model
:core:network   →  :core:model   (DTO만 노출; model 의존 없어도 무방)
:core:database  →  :core:model   (Entity만 노출; model 의존 없어도 무방)
:core:model →  (의존 없음, 순수 Android/Kotlin library)
```

**규칙:** feature 모듈끼리는 서로 의존하지 않는다. core는 feature를 의존하지 않는다.

## 파일 배치

| 모듈 | 소속 파일 |
|------|-----------|
| `:core:model` | `PokemonModels.kt` (PokemonListItem, PokemonDetail, StatItem, FavoriteItem) |
| `:core:network` | `PokeApiService`, `remote/dto/*`, `NetworkModule` (Retrofit/OkHttp/Json) |
| `:core:database` | `SimpleTestDatabase`, `FavoriteDao`, `FavoriteEntity`, `DatabaseModule` |
| `:core:data` | `PokemonRepository`, `FavoriteRepository`, `PokemonPagingSource`, `PokemonMapper` |
| `:core:designsystem` | `theme/`(Color, Theme, Type), 공통 drawable(`ic_favorite*`, `ic_arrow_back`, `bg_hero_card`, `bg_info_card`, `bg_type_chip`), `colors.xml`(values + values-night), `themes.xml` |
| `:core:ui` | 공통 Composable `PokemonRow`, `StateViews` + 이들이 참조하는 공통 string (`action_retry`, `cd_favorite`, `cd_unfavorite`, `dex_number` 등) |
| `:feature:list` | `ListScreen`, `ListViewModel`, `ListRoute` + nav 확장, `ic_home`, `list_title` / `tab_list` / `tab_favorites` string |
| `:feature:detail` | `DetailScreen`, `DetailViewModel`, `detail/util/*`(DetailUiState, DetailFormat), `detail_content.xml`·`item_stat.xml`·`item_type_chip.xml`, `DetailRoute` + nav 확장, detail string (`detail_*`, `cd_back`, `error_detail_load`) |
| `:feature:favorites` | `FavoritesScreen`, `FavoritesViewModel`, `FavoritesRoute` + nav 확장, favorites string (`favorites_*`) |
| `:app` | `MainActivity`, `SimpleTestApplication`, NavHost 조립 + 하단 탭, `app_name`, launcher 아이콘/mipmap, `backup_rules`/`data_extraction_rules` |

### 매핑 코드 배치 근거

`PokemonMapper`(DTO→model, Entity→model)와 `PokemonPagingSource`(ApiService + 매핑 + model)는 network·database·model을 **함께** 참조한다. 따라서 이 셋을 모두 의존하는 `:core:data`에 배치한다. `:core:network`는 DTO/ApiService만, `:core:database`는 Entity/Dao만 노출한다.

### 리소스 분리 주의

- string은 사용 위치 기준으로 모듈에 분산. 공통 문자열은 `:core:ui`로.
- drawable/theme/color는 `:core:designsystem`으로. 각 모듈이 자기 `R`을 가지므로 이동 후 `R` import 경로를 갱신한다.
- launcher 아이콘·mipmap·`app_name`은 `:app`에 남긴다.

## 네비게이션 디커플링

현재 `Routes.kt` + `SimpleTestNavHost.kt`가 모든 화면을 알고 있다. feature 독립을 위해:

- **각 feature가 자기 Route 타입과 `NavGraphBuilder.xScreen(...)` 확장을 소유한다.**
  - `ListRoute` → `:feature:list`, `DetailRoute` → `:feature:detail`, `FavoritesRoute` → `:feature:favorites`
- **cross-feature 이동(list → detail)은 feature 간 의존 대신 콜백 람다로 처리한다.**
  - 예: `NavGraphBuilder.listScreen(onPokemonClick: (Int) -> Unit)`
  - `:app`이 NavHost에서 `onPokemonClick = { id -> navController.navigate(DetailRoute(id)) }`로 연결
- 하단 탭(NavigationBar) + NavHost 조립은 `:app`이 소유한다.

결과: `:feature:list`는 `:feature:detail`을 알 필요가 없다.

## package / namespace 전략

package를 모듈에 맞춰 정렬한다 (namespace = package):

- `com.gowoon.simpletest.core.model` / `.core.network` / `.core.database` / `.core.data` / `.core.designsystem` / `.core.ui`
- `com.gowoon.simpletest.feature.list` / `.feature.detail` / `.feature.favorites`
- `:app`은 `com.gowoon.simpletest` 유지 (`applicationId` 불변)

## Convention Plugin (build-logic)

`build-logic/convention` 모듈에 재사용 plugin을 작성한다:

| plugin id | 대상 | 내용 |
|-----------|------|------|
| `simpletest.android.application` | `:app` | application plugin, compileSdk/minSdk/target 등 공통 android 설정 |
| `simpletest.android.library` | 순수 android lib (`:core:model` 등) | library plugin, 공통 android 설정 |
| `simpletest.android.library.compose` | compose lib (`:core:ui`, `:core:designsystem`) | library + compose |
| `simpletest.android.hilt` | Hilt 쓰는 모듈 | hilt + ksp |
| `simpletest.android.room` | `:core:database` | room + ksp |
| `simpletest.android.feature` | feature 모듈 | library.compose + hilt + navigation + `:core:ui`/`:core:model`/`:core:data` 공통 의존 묶음 |

- 공통 SDK/버전 값은 한 곳에서 관리 (convention plugin 상수 또는 `gradle.properties`).
- 의존성은 계속 `gradle/libs.versions.toml` version catalog로 관리.
- `:feature:detail`만 추가로 `buildFeatures { viewBinding = true; dataBinding = true }`.

## 마이그레이션 순서 (bottom-up)

각 단계 후 **빌드 통과를 확인**하고 커밋한다.

1. `build-logic` + convention plugin 골격 작성 (기존 `:app`에 `simpletest.android.application` 적용해 회귀 없음 확인)
2. `:core:model` 분리 → 빌드
3. `:core:network`, `:core:database` 분리 → 빌드
4. `:core:data` (repository / mapper / pagingSource) 분리 → 빌드
5. `:core:designsystem`, `:core:ui` 분리 → 빌드
6. `:feature:favorites` → `:feature:list` → `:feature:detail` 순 분리 → 각 빌드
7. `:app` 슬림화 (NavHost 조립·하단 탭만 유지) → 최종 빌드 + **실기기/에뮬레이터 앱 실행 확인** (list 스크롤/페이징, detail 진입, favorite 토글, favorites 탭)

## 검증 기준 (완료 정의)

- `./gradlew build`(또는 `assembleDebug`) 성공
- 앱 3개 화면이 기존과 동일하게 동작 (list 페이징, detail dataBinding 렌더, favorite 토글/영속, 탭 전환)
- feature 모듈 간 상호 의존 0 (그래프 규칙 준수)
- 기존 기능 회귀 없음 (동작 동일, 순수 구조 변경)

## 비목표 (out of scope)

- 기능 추가/변경 (순수 구조 리팩터링)
- domain/UseCase 레이어 도입
- Repository 인터페이스화 (현행 concrete `@Inject` 클래스 유지)
- 테스트 커버리지 확대 (기존 example 테스트는 `:app` 유지 또는 제거)
