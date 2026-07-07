# SimpleTest 모듈화 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 단일 `:app` 모듈을 NIA 스타일 멀티모듈(feature + core + build-logic convention plugin)로 재구성한다. 동작은 그대로, 구조만 변경한다.

**Architecture:** feature 모듈(list/detail/favorites)이 core 모듈(model/network/database/data/designsystem/ui)을 단방향 의존한다. feature끼리는 의존하지 않고, cross-feature 네비게이션은 `:app`이 콜백 람다로 조립한다. 공통 Gradle 설정은 `build-logic/convention` 모듈의 plugin으로 재사용한다.

**Tech Stack:** Kotlin 2.2.10, AGP 9.2.1(built-in Kotlin), Gradle 9.4.1, Jetpack Compose, Hilt 2.60, Room 2.8.4, Retrofit 3, Paging3, Coil3, Navigation Compose, KSP.

## Global Constraints

- **AGP 9.2.1 built-in Kotlin 사용** — 어떤 모듈에도 `org.jetbrains.kotlin.android` 플러그인을 적용하지 않는다 (built-in Kotlin과 충돌). `com.android.application`/`com.android.library` 적용만으로 Kotlin이 활성화된다.
- **applicationId 불변:** `com.gowoon.simpletest`
- **compileSdk = 36 (minorApiLevel 1), minSdk = 33, targetSdk = 36, JavaVersion.VERSION_11**
- **모든 의존성은 `gradle/libs.versions.toml` version catalog 경유.** 하드코딩 좌표 금지.
- **feature 모듈 간 상호 의존 0.** 의존 방향은 spec 그래프 준수.
- **package = namespace 정렬:** core는 `com.gowoon.simpletest.core.<name>`, feature는 `com.gowoon.simpletest.feature.<name>`, `:app`은 `com.gowoon.simpletest`.
- **각 태스크는 빌드 성공(`./gradlew assembleDebug`) 후 커밋으로 끝난다.** 순수 리팩터링이므로 단위 테스트 대신 컴파일/빌드 통과가 검증 기준이며, 최종 태스크에서 앱 실행으로 회귀를 확인한다.
- 참조 spec: `docs/superpowers/specs/2026-07-08-modularization-design.md`

---

### Task 1: build-logic convention plugin 골격

**Files:**
- Create: `build-logic/settings.gradle.kts`
- Create: `build-logic/convention/build.gradle.kts`
- Create: `build-logic/convention/src/main/kotlin/AndroidApplicationConventionPlugin.kt`
- Create: `build-logic/convention/src/main/kotlin/AndroidLibraryConventionPlugin.kt`
- Create: `build-logic/convention/src/main/kotlin/AndroidLibraryComposeConventionPlugin.kt`
- Create: `build-logic/convention/src/main/kotlin/AndroidHiltConventionPlugin.kt`
- Create: `build-logic/convention/src/main/kotlin/AndroidRoomConventionPlugin.kt`
- Create: `build-logic/convention/src/main/kotlin/AndroidFeatureConventionPlugin.kt`
- Create: `build-logic/convention/src/main/kotlin/KotlinAndroid.kt` (공통 설정 헬퍼)
- Modify: `gradle/libs.versions.toml` (plugin 아티팩트 + 신규 plugin id 추가)
- Modify: `settings.gradle.kts` (`includeBuild("build-logic")`)
- Modify: `app/build.gradle.kts` (기존 plugin alias → convention plugin id 로 교체)

**Interfaces:**
- Produces: plugin id `simpletest.android.application`, `simpletest.android.library`, `simpletest.android.library.compose`, `simpletest.android.hilt`, `simpletest.android.room`, `simpletest.android.feature`
- Produces: `Project.configureKotlinAndroid(CommonExtension)` 헬퍼 (compileSdk/minSdk/java 설정)

- [ ] **Step 1: version catalog에 gradle plugin 아티팩트 + plugin id 추가**

`gradle/libs.versions.toml` `[libraries]` 끝에 추가:

```toml
android-gradlePlugin = { group = "com.android.tools.build", name = "gradle", version.ref = "agp" }
kotlin-gradlePlugin = { group = "org.jetbrains.kotlin", name = "kotlin-gradle-plugin", version.ref = "kotlin" }
compose-compiler-gradlePlugin = { group = "org.jetbrains.kotlin", name = "compose-compiler-gradle-plugin", version.ref = "kotlin" }
ksp-gradlePlugin = { group = "com.google.devtools.ksp", name = "com.google.devtools.ksp.gradle.plugin", version.ref = "ksp" }
hilt-gradlePlugin = { group = "com.google.dagger", name = "hilt-android-gradle-plugin", version.ref = "hiltVersion" }
```

`[plugins]` 끝에 추가:

```toml
android-library = { id = "com.android.library", version.ref = "agp" }
```

- [ ] **Step 2: build-logic 빌드 설정 작성**

`build-logic/settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
include(":convention")
```

`build-logic/convention/build.gradle.kts`:

```kotlin
plugins {
    `kotlin-dsl`
}

group = "com.gowoon.simpletest.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.compiler.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.hilt.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "simpletest.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "simpletest.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidLibraryCompose") {
            id = "simpletest.android.library.compose"
            implementationClass = "AndroidLibraryComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "simpletest.android.hilt"
            implementationClass = "AndroidHiltConventionPlugin"
        }
        register("androidRoom") {
            id = "simpletest.android.room"
            implementationClass = "AndroidRoomConventionPlugin"
        }
        register("androidFeature") {
            id = "simpletest.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
    }
}
```

- [ ] **Step 3: 공통 Kotlin/Android 설정 헬퍼 작성**

`build-logic/convention/src/main/kotlin/KotlinAndroid.kt`:

```kotlin
import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project

internal fun Project.configureKotlinAndroid(
    commonExtension: CommonExtension<*, *, *, *, *, *>,
) {
    commonExtension.apply {
        compileSdk = 36

        defaultConfig {
            minSdk = 33
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_11
            targetCompatibility = JavaVersion.VERSION_11
        }
    }
}
```

> 참고: `compileSdk = 36`으로 단순화한다(기존 `release(36){ minorApiLevel = 1 }` 대신). minorApiLevel이 빌드에 반드시 필요하면 Step 8 빌드에서 에러로 드러나며, 그때 `:app`의 application convention에서만 DSL로 지정한다.

- [ ] **Step 4: application / library / compose convention 작성**

`build-logic/convention/src/main/kotlin/AndroidApplicationConventionPlugin.kt`:

```kotlin
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        extensions.configure<ApplicationExtension> {
            configureKotlinAndroid(this)
            defaultConfig.targetSdk = 36
        }
    }
}
```

`build-logic/convention/src/main/kotlin/AndroidLibraryConventionPlugin.kt`:

```kotlin
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        extensions.configure<LibraryExtension> {
            configureKotlinAndroid(this)
            defaultConfig.targetSdk = 36
        }
    }
}
```

`build-logic/convention/src/main/kotlin/AndroidLibraryComposeConventionPlugin.kt`:

```kotlin
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("simpletest.android.library")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<LibraryExtension> {
            buildFeatures.compose = true
        }
    }
}
```

- [ ] **Step 5: hilt / room convention 작성**

`build-logic/convention/src/main/kotlin/AndroidHiltConventionPlugin.kt`:

```kotlin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class AndroidHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")

        val libs = extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java).named("libs")
        dependencies {
            add("implementation", libs.findLibrary("google-dagger-hilt-android").get())
            add("ksp", libs.findLibrary("google-dagger-hilt-compiler").get())
        }
    }
}
```

`build-logic/convention/src/main/kotlin/AndroidRoomConventionPlugin.kt`:

```kotlin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class AndroidRoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")

        val libs = extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java).named("libs")
        dependencies {
            add("implementation", libs.findLibrary("androidx-room-runtime").get())
            add("implementation", libs.findLibrary("androidx-room-ktx").get())
            add("ksp", libs.findLibrary("androidx-room-compiler").get())
        }
    }
}
```

- [ ] **Step 6: feature convention 작성**

`build-logic/convention/src/main/kotlin/AndroidFeatureConventionPlugin.kt`:

```kotlin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("simpletest.android.library.compose")
        pluginManager.apply("simpletest.android.hilt")

        val libs = extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java).named("libs")
        dependencies {
            add("implementation", project(":core:model"))
            add("implementation", project(":core:data"))
            add("implementation", project(":core:ui"))
            add("implementation", project(":core:designsystem"))

            add("implementation", libs.findLibrary("androidx-navigation-compose").get())
            add("implementation", libs.findLibrary("androidx-hilt-navigation-compose").get())
            add("implementation", libs.findLibrary("androidx-lifecycle-viewmodel-compose").get())
            add("implementation", libs.findLibrary("androidx-lifecycle-runtime-compose").get())
            add("implementation", libs.findLibrary("kotlinx-serialization-json").get())
        }
    }
}
```

> 이 convention은 `:core:*` 프로젝트가 존재해야 최종 적용된다. feature 태스크(9~11)에서 실제로 적용하며, 그 전(Task 2~8) 빌드에는 영향 없다.

- [ ] **Step 7: settings.gradle.kts에 build-logic 포함**

`settings.gradle.kts` 최상단(모든 블록보다 위)에 추가:

```kotlin
pluginManagement {
    includeBuild("build-logic")
    repositories {
        // ... 기존 내용 유지
    }
    // ... 기존 plugins 블록 유지
}
```

기존 `pluginManagement { repositories { ... } }` 블록의 첫 줄에 `includeBuild("build-logic")`를 넣는다.

- [ ] **Step 8: `:app`을 application convention으로 전환**

`app/build.gradle.kts` `plugins` 블록 교체:

```kotlin
plugins {
    id("simpletest.android.application")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.dagger.hilt)
    alias(libs.plugins.ksp)
}
```

`android { }` 블록에서 `compileSdk`, `minSdk`, `targetSdk`, `compileOptions`는 convention이 담당하므로 제거하고, `namespace`, `applicationId`, `versionCode`, `versionName`, `testInstrumentationRunner`, `buildTypes`, `buildFeatures`만 남긴다:

```kotlin
android {
    namespace = "com.gowoon.simpletest"

    defaultConfig {
        applicationId = "com.gowoon.simpletest"
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    buildFeatures {
        compose = true
        viewBinding = true
        dataBinding = true
    }
}
```

dependencies 블록은 이 태스크에서 변경하지 않는다(아직 모든 코드가 `:app`에 있음).

- [ ] **Step 9: 빌드 검증**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL. (convention plugin 골격이 적용되고 앱이 기존과 동일하게 컴파일됨)

- [ ] **Step 10: Commit**

```bash
git add build-logic settings.gradle.kts app/build.gradle.kts gradle/libs.versions.toml
git commit -m "build: add build-logic convention plugins and apply to :app"
```

---

### Task 2: `:core:model` 추출

**Files:**
- Create: `core/model/build.gradle.kts`
- Create: `core/model/src/main/kotlin/com/gowoon/simpletest/core/model/PokemonModels.kt` (이동)
- Delete: `app/src/main/java/com/gowoon/simpletest/model/PokemonModels.kt`
- Modify: `settings.gradle.kts` (`include(":core:model")`)
- Modify: `app/build.gradle.kts` (`implementation(project(":core:model"))`)
- Modify: `:app`의 모든 `import com.gowoon.simpletest.model.*` → `com.gowoon.simpletest.core.model.*`

**Interfaces:**
- Produces: `com.gowoon.simpletest.core.model.{PokemonListItem, PokemonDetail, StatItem, FavoriteItem}` (필드 동일)

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts` 끝에 `include(":core:model")` 추가.

`core/model/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.library")
}

android {
    namespace = "com.gowoon.simpletest.core.model"
}
```

- [ ] **Step 2: 모델 파일 이동 + package 변경**

`app/.../model/PokemonModels.kt` 를 `core/model/src/main/kotlin/com/gowoon/simpletest/core/model/PokemonModels.kt` 로 이동하고, 첫 줄을 `package com.gowoon.simpletest.core.model` 로 변경. 내용은 동일.

- [ ] **Step 3: `:app` 의존 및 import 갱신**

`app/build.gradle.kts` dependencies 블록에 추가:
```kotlin
implementation(project(":core:model"))
```

`:app` 전체에서 model import 치환:
```bash
grep -rl "com.gowoon.simpletest.model" app/src/main | xargs sed -i '' 's/com\.gowoon\.simpletest\.model/com.gowoon.simpletest.core.model/g'
```

- [ ] **Step 4: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor: extract :core:model module"
```

---

### Task 3: `:core:network` 추출

**Files:**
- Create: `core/network/build.gradle.kts`
- Move: `app/.../data/remote/PokeApiService.kt` → `core/network/src/main/kotlin/com/gowoon/simpletest/core/network/PokeApiService.kt`
- Move: `app/.../data/remote/dto/PokemonDto.kt` → `core/network/.../core/network/dto/PokemonDto.kt`
- Move: `app/.../di/NetworkModule.kt` → `core/network/.../core/network/di/NetworkModule.kt`
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`

**Interfaces:**
- Consumes: (없음 — DTO는 자체 완결)
- Produces: `com.gowoon.simpletest.core.network.PokeApiService`, `...core.network.dto.{PokemonListResponseDto, PokemonListResultDto, PokemonDetailDto, ...}`, Hilt `NetworkModule`이 `PokeApiService`를 `@Provides`

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":core:network")`.

`core/network/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.library")
    id("simpletest.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.gowoon.simpletest.core.network"
}

dependencies {
    implementation(platform(libs.okhttp.bom))
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)
}
```

- [ ] **Step 2: 파일 이동 + package/import 변경**

세 파일을 이동하고 package 선언 변경:
- `PokeApiService.kt` → `package com.gowoon.simpletest.core.network`, dto import를 `com.gowoon.simpletest.core.network.dto.*`로
- `PokemonDto.kt` → `package com.gowoon.simpletest.core.network.dto`
- `NetworkModule.kt` → `package com.gowoon.simpletest.core.network.di`, `import com.gowoon.simpletest.core.network.PokeApiService`

- [ ] **Step 3: `:app`/`:core:data 예정 코드` import 갱신 + 의존 추가**

`app/build.gradle.kts`에 `implementation(project(":core:network"))` 추가. 아직 `:app`에 남아있는 mapper/pagingSource/repository가 `data.remote.*`를 참조하므로 치환:
```bash
grep -rl "com.gowoon.simpletest.data.remote" app/src/main | xargs sed -i '' \
  -e 's/com\.gowoon\.simpletest\.data\.remote\.dto/com.gowoon.simpletest.core.network.dto/g' \
  -e 's/com\.gowoon\.simpletest\.data\.remote/com.gowoon.simpletest.core.network/g'
```
네트워크 관련 라이브러리 의존(`retrofit`, `okhttp*`)은 `:core:network`로 옮겼으므로 `:app`의 dependencies에서는 제거해도 되지만, 아직 `:app`에 남은 코드가 직접 쓰지 않으면 이 태스크에서는 남겨두고 Task 12에서 정리한다.

- [ ] **Step 4: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor: extract :core:network module"
```

---

### Task 4: `:core:database` 추출

**Files:**
- Create: `core/database/build.gradle.kts`
- Move: `app/.../data/local/{SimpleTestDatabase,FavoriteDao,FavoriteEntity}.kt` → `core/database/.../core/database/`
- Move: `app/.../di/DatabaseModule.kt` → `core/database/.../core/database/di/DatabaseModule.kt`
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`

**Interfaces:**
- Produces: `com.gowoon.simpletest.core.database.{SimpleTestDatabase, FavoriteDao, FavoriteEntity}`, Hilt `DatabaseModule`이 `FavoriteDao` `@Provides`

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":core:database")`.

`core/database/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.library")
    id("simpletest.android.hilt")
    id("simpletest.android.room")
}

android {
    namespace = "com.gowoon.simpletest.core.database"
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
}
```

- [ ] **Step 2: 파일 이동 + package 변경**

네 파일 이동, package를 `com.gowoon.simpletest.core.database`(di는 `.di`)로 변경. `DatabaseModule`의 `import`를 `com.gowoon.simpletest.core.database.{SimpleTestDatabase, FavoriteDao}`로 갱신.

- [ ] **Step 3: `:app` 의존 추가 + import 갱신**

`app/build.gradle.kts`에 `implementation(project(":core:database"))`. `:app`에 남은 repository/mapper 참조 치환:
```bash
grep -rl "com.gowoon.simpletest.data.local" app/src/main | xargs sed -i '' 's/com\.gowoon\.simpletest\.data\.local/com.gowoon.simpletest.core.database/g'
```

- [ ] **Step 4: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor: extract :core:database module"
```

---

### Task 5: `:core:data` 추출

**Files:**
- Create: `core/data/build.gradle.kts`
- Move: `app/.../data/repository/{PokemonRepository,FavoriteRepository}.kt` → `core/data/.../core/data/repository/`
- Move: `app/.../data/mapper/PokemonMapper.kt` → `core/data/.../core/data/mapper/PokemonMapper.kt`
- Move: `app/.../data/remote/PokemonPagingSource.kt` → `core/data/.../core/data/PokemonPagingSource.kt`
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`

**Interfaces:**
- Consumes: `:core:network`(PokeApiService, dto), `:core:database`(FavoriteDao, FavoriteEntity), `:core:model`
- Produces: `com.gowoon.simpletest.core.data.repository.{PokemonRepository, FavoriteRepository}` (concrete `@Inject @Singleton` 클래스, 시그니처 기존과 동일)

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":core:data")`.

`core/data/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.library")
    id("simpletest.android.hilt")
}

android {
    namespace = "com.gowoon.simpletest.core.data"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.paging.runtime)
}
```

- [ ] **Step 2: 파일 이동 + package/import 정리**

- `PokemonRepository.kt` → `package com.gowoon.simpletest.core.data.repository`. import: `core.network.PokeApiService`, `core.data.PokemonPagingSource`, `core.data.mapper.toDetail`, `core.model.*`.
- `FavoriteRepository.kt` → `package com.gowoon.simpletest.core.data.repository`. import: `core.database.{FavoriteDao, FavoriteEntity}`, `core.data.mapper.toFavoriteItem`, `core.model.FavoriteItem`.
- `PokemonMapper.kt` → `package com.gowoon.simpletest.core.data.mapper`. import: `core.database.FavoriteEntity`, `core.network.dto.*`, `core.model.*`.
- `PokemonPagingSource.kt` → `package com.gowoon.simpletest.core.data`. import: `core.network.PokeApiService`, `core.data.mapper.toListItem`, `core.model.PokemonListItem`.

- [ ] **Step 3: `:app` 의존 추가 + import 갱신**

`app/build.gradle.kts`에 `implementation(project(":core:data"))`. `:app`에 남은 ViewModel들의 repository import 치환:
```bash
grep -rl "com.gowoon.simpletest.data.repository" app/src/main | xargs sed -i '' 's/com\.gowoon\.simpletest\.data\.repository/com.gowoon.simpletest.core.data.repository/g'
```

- [ ] **Step 4: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor: extract :core:data module"
```

---

### Task 6: `:core:designsystem` 추출

**Files:**
- Create: `core/designsystem/build.gradle.kts`
- Move: `app/.../ui/theme/{Color,Theme,Type}.kt` → `core/designsystem/.../core/designsystem/theme/`
- Move: 공통 drawable `res/drawable/{ic_favorite,ic_favorite_filled,ic_favorite_border,ic_arrow_back,bg_hero_card,bg_info_card,bg_type_chip}.xml` → `core/designsystem/src/main/res/drawable/`
- Move: `res/values/colors.xml`, `res/values-night/colors.xml`, `res/values/themes.xml` → `core/designsystem/src/main/res/values{,-night}/`
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`

**Interfaces:**
- Produces: `com.gowoon.simpletest.core.designsystem.theme.SimpleTestTheme` (Composable), color/type 심볼. 공통 drawable/color/theme 리소스.

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":core:designsystem")`.

`core/designsystem/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.library.compose")
}

android {
    namespace = "com.gowoon.simpletest.core.designsystem"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
```

- [ ] **Step 2: theme 코드 이동 + package 변경**

`Color.kt`, `Theme.kt`, `Type.kt` 이동, package를 `com.gowoon.simpletest.core.designsystem.theme`로 변경. `SimpleTestTheme` 이름 유지.

- [ ] **Step 3: 리소스 이동**

위 drawable/values 리소스를 designsystem 모듈로 이동. `themes.xml`의 parent나 attr가 `:app`에서만 쓰는 것(예: launcher theme)이라면 그 항목만 `:app`에 남긴다.

- [ ] **Step 4: `:app` 의존 + import 갱신**

`app/build.gradle.kts`에 `implementation(project(":core:designsystem"))`. theme import 치환:
```bash
grep -rl "com.gowoon.simpletest.ui.theme" app/src/main | xargs sed -i '' 's/com\.gowoon\.simpletest\.ui\.theme/com.gowoon.simpletest.core.designsystem.theme/g'
```

- [ ] **Step 5: 빌드 검증 (리소스 R 참조 주의)**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL. 실패 시 옮긴 drawable/color를 참조하는 `R.drawable.*`/`R.color.*`가 이제 designsystem의 R에 있으므로, 참조하는 Compose/layout 코드의 `R` import를 `com.gowoon.simpletest.core.designsystem.R`로 바꾸거나(코드), layout의 `@drawable/...`는 모듈 병합되어 그대로 동작하는지 확인한다. Compose에서 쓰는 `painterResource(R.drawable.x)`는 해당 R import 갱신이 필요하다.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor: extract :core:designsystem module"
```

---

### Task 7: `:core:ui` 추출

**Files:**
- Create: `core/ui/build.gradle.kts`
- Move: `app/.../ui/components/{PokemonRow,StateViews}.kt` → `core/ui/.../core/ui/`
- Move: 공통 string(`action_retry`, `cd_favorite`, `cd_unfavorite`, `cd_back`, `dex_number`) → `core/ui/src/main/res/values/strings.xml` (신규)
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`, `app/.../res/values/strings.xml`

**Interfaces:**
- Consumes: `:core:model`, `:core:designsystem`
- Produces: `com.gowoon.simpletest.core.ui.PokemonRow(...)`, `com.gowoon.simpletest.core.ui.{StateView 관련 Composable}` (시그니처 기존과 동일)

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":core:ui")`.

`core/ui/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.library.compose")
}

android {
    namespace = "com.gowoon.simpletest.core.ui"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil)
}
```

- [ ] **Step 2: 컴포넌트 이동 + package/R 갱신**

`PokemonRow.kt`, `StateViews.kt` 이동, package를 `com.gowoon.simpletest.core.ui`로 변경. `StateViews`가 쓰는 `com.gowoon.simpletest.R` import를 `com.gowoon.simpletest.core.ui.R`로 변경.

- [ ] **Step 3: 공통 string 이동**

`core/ui/src/main/res/values/strings.xml` 생성해 공통 문자열 5종을 옮기고, `app/.../res/values/strings.xml`에서는 제거.

- [ ] **Step 4: `:app` 의존 + import 갱신**

`app/build.gradle.kts`에 `implementation(project(":core:ui"))`. component import 치환:
```bash
grep -rl "com.gowoon.simpletest.ui.components" app/src/main | xargs sed -i '' 's/com\.gowoon\.simpletest\.ui\.components/com.gowoon.simpletest.core.ui/g'
```

- [ ] **Step 5: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor: extract :core:ui module"
```

---

### Task 8: `:feature:favorites` 추출

**Files:**
- Create: `feature/favorites/build.gradle.kts`
- Move: `app/.../ui/favorites/{FavoritesScreen,FavoritesViewModel}.kt` → `feature/favorites/.../feature/favorites/`
- Create: `feature/favorites/.../feature/favorites/FavoritesNavigation.kt` (`FavoritesRoute` + `NavGraphBuilder.favoritesScreen(...)` 확장)
- Move: favorites string(`favorites_title`, `favorites_sort_caption`, `favorites_empty`) → `feature/favorites/src/main/res/values/strings.xml`
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`, `app/.../res/values/strings.xml`, `app/.../ui/navigation/Routes.kt`(FavoritesRoute 제거), `SimpleTestNavHost.kt`

**Interfaces:**
- Consumes: `:core:data`(FavoriteRepository), `:core:ui`(PokemonRow), `:core:model`
- Produces: `com.gowoon.simpletest.feature.favorites.FavoritesRoute` (`@Serializable object`), `NavGraphBuilder.favoritesScreen(onPokemonClick: (Int) -> Unit)`

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":feature:favorites")`.

`feature/favorites/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.feature")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.gowoon.simpletest.feature.favorites"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
```

- [ ] **Step 2: 화면/뷰모델 이동 + package 변경**

`FavoritesScreen.kt`, `FavoritesViewModel.kt` 이동, package를 `com.gowoon.simpletest.feature.favorites`로. import 갱신: repository는 `core.data.repository`, PokemonRow는 `core.ui`, model은 `core.model`, string R은 `com.gowoon.simpletest.feature.favorites.R`.

- [ ] **Step 3: navigation 확장 작성**

`FavoritesNavigation.kt`:

```kotlin
package com.gowoon.simpletest.feature.favorites

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
object FavoritesRoute

fun NavGraphBuilder.favoritesScreen(onPokemonClick: (Int) -> Unit) {
    composable<FavoritesRoute> {
        FavoritesScreen(onPokemonClick = onPokemonClick)
    }
}
```

> `FavoritesScreen`의 시그니처가 클릭 콜백을 받도록 조정한다(기존이 NavController를 직접 받았다면 `onPokemonClick: (Int) -> Unit` 파라미터로 변경).

- [ ] **Step 4: string 이동 + Routes/`:app` 정리**

favorites string 3종을 feature 모듈로 이동, `:app` strings.xml에서 제거. `app/.../ui/navigation/Routes.kt`에서 `FavoritesRoute` 제거. `SimpleTestNavHost.kt`는 아직 컴파일되어야 하므로, favorites 관련 부분을 `favoritesScreen(onPokemonClick = { navController.navigate(DetailRoute(it)) })` 호출로 교체하고 `import com.gowoon.simpletest.feature.favorites.*` 추가.

`app/build.gradle.kts`에 `implementation(project(":feature:favorites"))` 추가.

- [ ] **Step 5: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor: extract :feature:favorites module"
```

---

### Task 9: `:feature:list` 추출

**Files:**
- Create: `feature/list/build.gradle.kts`
- Move: `app/.../ui/list/{ListScreen,ListViewModel}.kt` → `feature/list/.../feature/list/`
- Create: `feature/list/.../feature/list/ListNavigation.kt` (`ListRoute` + `NavGraphBuilder.listScreen(...)`)
- Move: `res/drawable/ic_home.xml` → `feature/list/src/main/res/drawable/` (하단 탭 아이콘이 `:app`에서 쓰이면 `:app`에 유지; 판단은 Step 4)
- Move: list string(`list_title`) → feature 모듈. `tab_list`/`tab_favorites`는 하단 탭(`:app`)에서 쓰므로 `:app` 유지.
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`, `Routes.kt`, `SimpleTestNavHost.kt`, `app/.../res/values/strings.xml`

**Interfaces:**
- Consumes: `:core:data`(PokemonRepository, FavoriteRepository), `:core:ui`(PokemonRow), `:core:model`
- Produces: `com.gowoon.simpletest.feature.list.ListRoute` (`@Serializable object`), `NavGraphBuilder.listScreen(onPokemonClick: (Int) -> Unit)`

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":feature:list")`.

`feature/list/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.feature")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.gowoon.simpletest.feature.list"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
}
```

- [ ] **Step 2: 화면/뷰모델 이동 + package/import 변경**

`ListScreen.kt`, `ListViewModel.kt` 이동, package `com.gowoon.simpletest.feature.list`. repository→`core.data.repository`, PokemonRow/StateViews→`core.ui`, model→`core.model`, R→`feature.list.R`.

- [ ] **Step 3: navigation 확장 작성**

`ListNavigation.kt`:

```kotlin
package com.gowoon.simpletest.feature.list

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
object ListRoute

fun NavGraphBuilder.listScreen(onPokemonClick: (Int) -> Unit) {
    composable<ListRoute> {
        ListScreen(onPokemonClick = onPokemonClick)
    }
}
```

`ListScreen` 시그니처를 `onPokemonClick: (Int) -> Unit`을 받도록 조정.

- [ ] **Step 4: 리소스/Routes/`:app` 정리**

`ic_home.xml`은 하단 탭 아이콘으로 `:app`의 `SimpleTestNavHost`가 쓰므로 **`:app`에 유지**. `list_title` string만 feature로 이동, `tab_*`는 `:app` 유지. `Routes.kt`에서 `ListRoute` 제거. `SimpleTestNavHost.kt`의 list 부분을 `listScreen(onPokemonClick = { navController.navigate(DetailRoute(it)) })`로 교체, import 추가. `app/build.gradle.kts`에 `implementation(project(":feature:list"))`.

- [ ] **Step 5: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor: extract :feature:list module"
```

---

### Task 10: `:feature:detail` 추출 (viewBinding + dataBinding)

**Files:**
- Create: `feature/detail/build.gradle.kts`
- Move: `app/.../ui/detail/{DetailScreen,DetailViewModel}.kt` + `ui/detail/util/{DetailUiState,DetailFormat}.kt` → `feature/detail/.../feature/detail/{,util/}`
- Create: `feature/detail/.../feature/detail/DetailNavigation.kt` (`DetailRoute` + `NavGraphBuilder.detailScreen(...)`)
- Move: `res/layout/{detail_content,item_stat,item_type_chip}.xml` → `feature/detail/src/main/res/layout/`
- Move: `res/drawable/{그 외 detail 전용}` (없으면 skip), detail string(`detail_*`, `error_detail_load`) → feature 모듈
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`, `Routes.kt`(삭제), `SimpleTestNavHost.kt`, `app/.../res/values/strings.xml`

**Interfaces:**
- Consumes: `:core:data`(PokemonRepository, FavoriteRepository), `:core:model`
- Produces: `com.gowoon.simpletest.feature.detail.DetailRoute` (`@Serializable data class DetailRoute(val pokemonId: Int)`), `NavGraphBuilder.detailScreen(onBack: () -> Unit)`

- [ ] **Step 1: 모듈 등록**

`settings.gradle.kts`에 `include(":feature:detail")`.

`feature/detail/build.gradle.kts`:

```kotlin
plugins {
    id("simpletest.android.feature")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.gowoon.simpletest.feature.detail"
    buildFeatures {
        viewBinding = true
        dataBinding = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui.viewbinding)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil)
}
```

- [ ] **Step 2: 코드 이동 + package/import 변경**

`DetailScreen.kt`, `DetailViewModel.kt`, `util/DetailUiState.kt`, `util/DetailFormat.kt` 이동. package `com.gowoon.simpletest.feature.detail`(util은 `.util`). import: repository→`core.data.repository`, model→`core.model`. dataBinding 생성 클래스는 이제 `com.gowoon.simpletest.feature.detail.databinding.*`, `DetailScreen`의 `import com.gowoon.simpletest.databinding.*` → `com.gowoon.simpletest.feature.detail.databinding.*`.

- [ ] **Step 3: layout 이동 + dataBinding import 수정**

세 layout 이동. `detail_content.xml`의 `<import type="com.gowoon.simpletest.ui.detail.util.DetailFormatKt" />`를 `com.gowoon.simpletest.feature.detail.util.DetailFormatKt`로 변경. `<variable>`의 model 타입 참조가 `com.gowoon.simpletest.model.*`라면 `com.gowoon.simpletest.core.model.*`로 변경.

- [ ] **Step 4: navigation 확장 작성**

`DetailNavigation.kt`:

```kotlin
package com.gowoon.simpletest.feature.detail

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data class DetailRoute(val pokemonId: Int)

fun NavGraphBuilder.detailScreen(onBack: () -> Unit) {
    composable<DetailRoute> {
        DetailScreen(onBack = onBack)
    }
}
```

`DetailViewModel`은 `SavedStateHandle.toRoute<DetailRoute>()`로 `pokemonId`를 읽으므로 `DetailRoute` import를 같은 패키지 것으로 갱신. `DetailScreen`이 `onBack` 콜백을 받도록 조정.

- [ ] **Step 5: string/Routes/`:app` 정리**

detail string을 feature로 이동, `:app`에서 제거. `Routes.kt`는 이제 비므로 삭제. `SimpleTestNavHost.kt`의 detail 부분을 `detailScreen(onBack = { navController.popBackStack() })`로 교체하고 `import com.gowoon.simpletest.feature.detail.*`. cross-feature 이동에 쓰는 `DetailRoute`도 이 import로 해결. `app/build.gradle.kts`에 `implementation(project(":feature:detail"))`.

- [ ] **Step 6: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "refactor: extract :feature:detail module"
```

---

### Task 11: `:app` 슬림화 및 dependencies 정리

**Files:**
- Modify: `app/build.gradle.kts` (feature/core로 옮긴 라이브러리 의존 제거, 남은 것만 유지)
- Modify: `app/.../ui/navigation/SimpleTestNavHost.kt` (최종 조립 형태 확인)
- Verify: `MainActivity.kt`, `SimpleTestApplication.kt` (import만 갱신됨)

**Interfaces:**
- Consumes: 모든 feature의 `xRoute` + `xScreen` 확장, `:core:designsystem`의 `SimpleTestTheme`

- [ ] **Step 1: `:app` dependencies 정리**

`app/build.gradle.kts` dependencies를 아래로 정리 (data/network/db/coil/room/retrofit 등 하위 모듈로 이동한 것 제거):

```kotlin
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":feature:list"))
    implementation(project(":feature:detail"))
    implementation(project(":feature:favorites"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.google.dagger.hilt.android)
    ksp(libs.google.dagger.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
```

`:app`은 여전히 `@HiltAndroidApp`을 갖고 있으므로 hilt convention 대신 alias plugin 유지 확인(Task 1 Step 8에서 hilt/ksp alias 유지됨).

- [ ] **Step 2: NavHost 최종 형태 확인**

`SimpleTestNavHost.kt`가 다음 형태인지 확인 (import는 각 feature 패키지):

```kotlin
NavHost(navController, startDestination = ListRoute) {
    listScreen(onPokemonClick = { navController.navigate(DetailRoute(it)) })
    favoritesScreen(onPokemonClick = { navController.navigate(DetailRoute(it)) })
    detailScreen(onBack = { navController.popBackStack() })
}
```

하단 탭(NavigationBar)은 `ListRoute`/`FavoritesRoute`를 참조하며 `:app`에서 두 feature 모듈을 의존하므로 접근 가능.

- [ ] **Step 3: 빌드 검증**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "refactor: slim down :app to navigation assembly"
```

---

### Task 12: 전체 검증 및 앱 실행 회귀 확인

**Files:** (없음 — 검증 전용)

- [ ] **Step 1: 클린 빌드**

Run: `./gradlew clean assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 2: 모듈 그래프 규칙 확인**

Run:
```bash
grep -rn "feature:" feature/*/build.gradle.kts
```
Expected: 어떤 feature의 build.gradle.kts에도 다른 `:feature:*` 의존이 없어야 한다(출력에 project(":feature:...")가 없음). core는 feature를 의존하지 않음도 확인:
```bash
grep -rn "project(\":feature" core/*/build.gradle.kts
```
Expected: 출력 없음.

- [ ] **Step 3: 앱 설치 및 실행 (에뮬레이터/기기)**

Run:
```bash
./gradlew :app:installDebug
adb shell am start -n com.gowoon.simpletest/.MainActivity
```
Expected: 앱 실행. 수동 확인 항목:
- 목록 화면: 포켓몬 리스트 표시 + 스크롤 시 페이징 로드
- 목록 항목의 favorite 토글 동작
- 항목 탭 → 상세 화면 진입 (dataBinding 레이아웃 정상 렌더: 타입 칩, 능력치, 키/몸무게)
- 상세에서 뒤로가기 동작
- 하단 탭으로 '좋아요' 이동 → 토글한 항목이 최근순으로 표시
- 앱 재시작 후 favorite 영속(Room) 유지

- [ ] **Step 4: 최종 커밋 (필요 시)**

검증 중 수정이 있었다면:
```bash
git add -A
git commit -m "fix: resolve modularization regressions"
```
없으면 스킵.

---

## 참고: import 일괄 치환 주의사항

- 위 `sed -i ''`는 macOS(BSD sed) 문법이다. 치환 후 반드시 `git diff`로 의도치 않은 매칭(부분 문자열)이 없는지 확인한다.
- `R` 클래스 import는 리소스가 물리적으로 이동한 모듈 기준으로 갱신해야 한다. Compose의 `stringResource(R.string.x)`/`painterResource(R.drawable.x)`는 `R` import 경로에 민감하므로, 각 파일이 실제로 참조하는 리소스가 어느 모듈로 갔는지에 따라 `R` import를 정한다.
- dataBinding 생성 클래스(`*Binding`)의 패키지는 모듈 namespace를 따른다: `:feature:detail`로 옮기면 `com.gowoon.simpletest.feature.detail.databinding.*`.
