// Kotlin/JVM laboratory + one isolated Android validation library (no app, no release): Android runtime stays with Work. Plugin versions match the pinned source.
plugins {
    kotlin("jvm") version "2.4.20" apply false
    kotlin("plugin.serialization") version "2.4.20" apply false
    // Module de validation Android isolé (outdoor-android-probe) : versions des références produit.
    id("com.android.library") version "9.4.0" apply false
}
allprojects { dependencyLocking { lockAllConfigurations() } }
