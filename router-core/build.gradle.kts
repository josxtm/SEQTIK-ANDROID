plugins { kotlin("jvm") version "2.1.20" }
kotlin { jvmToolchain(21) }
dependencies { implementation(project(":tik-core")); testImplementation("junit:junit:4.13.2") }
tasks.test { testLogging { events("failed", "skipped") }; systemProperty("traceDir", layout.buildDirectory.dir("traces").get().asFile.absolutePath) }
