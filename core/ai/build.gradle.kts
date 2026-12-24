plugins {
    alias(libs.plugins.studynook.android.library)
    alias(libs.plugins.studynook.android.hilt)
}
android { namespace = "com.studynookbible.core.ai" }
dependencies {
    implementation(project(":core:domain"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.litertlm.android)
}
