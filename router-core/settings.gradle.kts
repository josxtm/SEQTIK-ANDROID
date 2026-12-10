pluginManagement { repositories { mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "seqtik-router-core"
include(":tik-core")
project(":tik-core").projectDir = file("../tik-core")
