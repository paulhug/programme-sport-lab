// Topologie OSM candidate de Work, COMPILÉE TELLE QUELLE depuis docs/source/platform/OsmTopologyEvidence.kt
// (copie textuelle Work 103205be), plus un adaptateur vers EvidenceSources.Placed (route-safety-v2).
// Aucun réseau, aucun verdict nouveau.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
sourceSets.named("main") {
    kotlin.srcDir(rootProject.file("docs/source/platform"))
    kotlin.include("OsmTopologyEvidence.kt", "com/programmesport/topology/**", "com/programmesport/compare/**", "com/programmesport/track/**", "com/programmesport/relief/**", "com/programmesport/pipeline/**", "com/programmesport/offline/**", "com/programmesport/multisport/**", "com/programmesport/place/**", "com/programmesport/messages/**", "com/programmesport/outdoor/**", "com/programmesport/nav/**", "com/programmesport/privacy/**", "com/programmesport/outing/**")
}
dependencies {
    api(project(":domain-model")); implementation(project(":engine-core")); api(project(":route-safety-v2")); implementation(project(":map-v2"))
    implementation(project(":route-export-v2")); testImplementation("junit:junit:4.13.2")
}
// Les tests lisent docs/grok (style MapLibre, exemples) : entrées déclarées pour que Gradle ne les croie pas à jour à tort.
tasks.named<Test>("test") { inputs.dir(rootProject.file("docs/grok/maplibre")) }
