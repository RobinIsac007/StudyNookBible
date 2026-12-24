plugins {
    alias(libs.plugins.studynook.android.library)
}
android { namespace = "com.studynookbible.core.ui" }
dependencies {
    api(libs.androidx.lifecycle.viewmodel)
    api(libs.kotlinx.coroutines.android)
}
