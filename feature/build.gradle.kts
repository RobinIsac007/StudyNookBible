plugins {
    alias(libs.plugins.studynook.android.library)
    alias(libs.plugins.studynook.android.compose)
    alias(libs.plugins.studynook.android.hilt)
}

android { namespace = "com.studynookbible.feature" }

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
}
