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
