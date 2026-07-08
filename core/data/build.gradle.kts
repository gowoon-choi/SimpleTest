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
