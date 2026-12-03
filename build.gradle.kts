plugins {
    id("com.android.application") version "9.5.1" apply false
    // AGP 9 has built-in Kotlin; this only pins the Kotlin version on the classpath.
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("io.github.takahirom.roborazzi") version "1.78.0" apply false
}
