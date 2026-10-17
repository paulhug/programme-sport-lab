// Module de VALIDATION Android isolé (bibliothèque) : aucune application utilisateur, aucune permission,
// aucune clé de signature produit. Seul l'APK de test (instrumentation) est construit, avec un applicationId de test.
plugins { id("com.android.library") }

android {
    namespace = "com.programmesport.outdoorprobe"
    compileSdk = 37
    defaultConfig {
        minSdk = 34
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    testNamespace = "com.programmesport.outdoorprobe.test"
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric SDK 36 sous JDK 21 : accès aux internes FileDescriptor (sinon « raw FileDescriptor internals »).
        unitTests.all {
            it.jvmArgs("--add-exports", "java.base/jdk.internal.access=ALL-UNNAMED", "--add-opens", "java.base/java.io=ALL-UNNAMED")
            // Robolectric : SDK 36 exige Java 21. Sous JDK 17, seul SDK 34 (= minSdk) est exécuté, et c'est dit.
            if (!JavaVersion.current().isCompatibleWith(JavaVersion.VERSION_21)) it.systemProperty("robolectric.enabledSdks", "34")
        }
    }
    sourceSets {
        // Mêmes tests en Robolectric (JVM) et en instrumentation (émulateur/appareil).
        getByName("test").kotlin.srcDir("src/sharedTest/kotlin")
        getByName("androidTest").kotlin.srcDir("src/sharedTest/kotlin")
        // Fixtures publiques déjà versionnées (licences : docs/grok/corpus/corpus.tsv), servies en assets de test.
        listOf("test", "androidTest").forEach { s ->
            getByName(s).assets.srcDirs(
                rootProject.file("osm-topology-lab/src/test/resources"),
                rootProject.file("connectors/src/test/resources/run52-public-trek"),
                rootProject.file("map-v2/src/test/resources/rge-alti"),
                rootProject.file("engine-core/src/test/resources"),
            )
        }
    }
    packaging { resources.excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.kotlin_module") }
}

dependencies {
    implementation(project(":osm-topology-lab"))
    implementation(project(":route-export-v2"))
    implementation(project(":map-v2"))
    implementation(project(":route-safety-v2"))
    implementation(project(":engine-core"))
    implementation(project(":domain-model"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
