pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "ProgrammeSportLab"
include(":domain-model", ":engine-core", ":content", ":map-v2", ":route-safety-v2", ":route-export-v2", ":osm-topology-lab", ":outdoor-android-probe")
