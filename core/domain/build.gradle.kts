plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}
android { namespace = "com.studynookbible.core.domain"; compileSdk = 37; defaultConfig { minSdk = 26 } }
kotlin { jvmToolchain(17) }
dependencies { implementation(libs.kotlinx.coroutines.android); implementation("javax.inject:javax.inject:1") }

