// Pure Kotlin/JVM laboratory: Android runtime stays with Work. Plugin versions match the pinned source.
plugins {
    kotlin("jvm") version "2.4.20" apply false
    kotlin("plugin.serialization") version "2.4.20" apply false
    id("com.android.library") version "9.4.0" apply false
}
allprojects { dependencyLocking { lockAllConfigurations() } }
