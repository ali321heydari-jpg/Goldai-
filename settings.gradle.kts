pluginManagement { repositories { google(); maven("https://maven-central.storage-download.googleapis.com/maven2"); mavenCentral(); gradlePluginPortal() } }
// Google's official Maven Central mirror BEFORE mavenCentral: Gradle does NOT fail over to the
// next repo on HTTP 429 (only on 404), and repo.maven.apache.org aggressively rate-limits some
// CI/sandbox IPs. Same artifacts, same order of magnitude latency — just resilient.
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); maven("https://maven-central.storage-download.googleapis.com/maven2"); mavenCentral() } }
rootProject.name = "GoldAIAnalyst"
include(":app")
