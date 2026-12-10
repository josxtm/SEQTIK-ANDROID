plugins { kotlin("jvm") version "2.1.20" }

group = "org.mwave.seqtik"

version = "0.2.0-f02"

kotlin { jvmToolchain(21) }

dependencies { testImplementation("junit:junit:4.13.2") }

tasks.test { testLogging { events("failed", "skipped") } }

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
