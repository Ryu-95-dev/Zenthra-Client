pluginManagement {
	repositories {
		mavenCentral()
		gradlePluginPortal()
		maven("https://maven.fabricmc.net/") { name = "Fabric" }
		maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
	}
	plugins {
		// The same Kotlin as PolyCompose and Fabric Language Kotlin.
		kotlin("jvm") version "2.5.0"
		kotlin("plugin.compose") version "2.5.0"
	}
}

plugins {
	// One source tree for every Minecraft version: https://stonecutter.kikugie.dev
	id("dev.kikugie.stonecutter") version "0.10.1"
	id("dev.kikugie.loom-back-compat") version "0.4.3"
}

stonecutter {
	create(rootProject) {
		versions("1.21.1", "1.21.10", "1.21.11", "26.1.2", "26.2", "26.3", "26.4.1")
		vcsVersion = "26.4.1"
	}
}

rootProject.name = "zenthra-client"
