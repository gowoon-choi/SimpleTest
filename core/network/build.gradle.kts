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
