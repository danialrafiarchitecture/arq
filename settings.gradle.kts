pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "LedgerAI"
include(":app")

include(":captureFixture")
project(":captureFixture").projectDir=file("qa/capture-fixture")
