plugins {
    alias(libs.plugins.studynook.android.library)
}
android { namespace = "com.studynookbible.core.domain" }
dependencies {
    implementation(libs.kotlinx.coroutines.android)
    implementation("javax.inject:javax.inject:1")
    testImplementation(libs.junit)
}
