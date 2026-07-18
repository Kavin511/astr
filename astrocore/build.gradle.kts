plugins {
    // Version-less: the Kotlin plugin is already on the classpath (the root
    // declares the Kotlin compiler plugins), so requesting a version here would
    // fail the compatibility check in a multi-module build.
    id("org.jetbrains.kotlin.jvm")
}

// Pure-Kotlin/JVM module: the on-device astrology engine (kundli + Guna Milan).
// No Android dependencies -> fast JVM unit tests, validated against the golden
// vectors exported from the Python reference engine (engine/golden/).
// The astronomy is behind the Ephemeris seam; a Swiss Ephemeris backend plugs
// in as a later slice.

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Swiss Ephemeris — pure-Java port (Moshier ephemeris, no data files).
    implementation(libs.swisseph)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.serialization.json)
}
