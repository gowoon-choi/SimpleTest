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
