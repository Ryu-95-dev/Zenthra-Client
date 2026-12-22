plugins {
	kotlin("jvm")
	kotlin("plugin.compose")
	id("dev.kikugie.loom-back-compat")
}

val minecraftVersion = sc.current.version
val java = if (sc.current.parsed >= "26.1") 25 else 21
// Newer versions of the game have no other names than their own.
val namespace = if (sc.current.parsed >= "26.1") "official" else "named"
fun property(name: String) = providers.gradleProperty(name).orNull ?: project.property(name) as String

version = "${property("mod_version")}+$minecraftVersion"
base.archivesName = "zenthra-client"

repositories {
	mavenCentral()
	google()
	maven("https://repo.polyfrost.org/releases") { content { includeGroupAndSubgroups("org.polyfrost") } }
	maven("https://redirector.kotlinlang.org/maven/compose-dev") { content { includeGroupAndSubgroups("org.jetbrains") } }
}

loom {
	accessWidenerPath = rootProject.file("src/client/resources/zenthra-$namespace.accesswidener")
	splitEnvironmentSourceSets()
	mods {
		create("zenthra") {
			sourceSet(sourceSets["main"])
			sourceSet(sourceSets["client"])
		}
	}
}

dependencies {
	minecraft("com.mojang:minecraft:$minecraftVersion")
	loomx.applyMojangMappings()
	modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")
	modImplementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")

	// The interface engine and the components of OneClient, as published by Polyfrost.
	implementation("net.fabricmc:fabric-language-kotlin:${property("kotlin_version")}")
	modImplementation("org.polyfrost:polycompose-${property("polycompose_minecraft")}-fabric:${property("polycompose_version")}") {
		exclude(group = "net.fabricmc", module = "fabric-language-kotlin")
	}
	for (library in listOf("org.polyfrost.design:design-ui", "org.polyfrost.design:design-tokens")) {
		implementation(include("$library:${property("design_version")}") { isTransitive = false })
	}
	// Reads what is playing on the computer. Its own needs, Gson and JNA, come with the game.
	implementation(include("org.polyfrost:MediaSession:2.0.0") { isTransitive = false })
	for (library in listOf("adventure-api", "adventure-key", "adventure-text-serializer-plain")) {
		implementation(include("net.kyori:$library:4.25.0") { isTransitive = false })
	}
	for (library in listOf("examination-api", "examination-string")) {
		implementation(include("net.kyori:$library:1.3.0") { isTransitive = false })
	}

	testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Opens the real game, plays through the menus and takes pictures: gradlew :<version>:runClientGameTest
fabricApi {
	configureTests {
		createSourceSet = true
		modId = "zenthra-test"
		enableGameTests = false
		enableClientGameTests = true
	}
}

// ZENTHRA_MODS: a folder of other mods to play the same test with, as the launcher installs them.
System.getenv("ZENTHRA_MODS")?.let { folder -> loom.runs.named("clientGameTest") { vmArg("-Dfabric.addMods=$folder/$minecraftVersion") } }

kotlin {
	compilerOptions {
		jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(java.toString())
		optIn.addAll("org.polyfrost.design.ui.ExperimentalDesignUiApi", "org.polyfrost.design.ui.InternalDesignUiApi", "androidx.compose.foundation.ExperimentalFoundationApi")
	}
}

tasks {
	// fabric.mod.json lives with the client code: the mod does nothing on a server.
	named<ProcessResources>("processClientResources") {
		val values = mapOf("version" to version.toString(), "minecraft" to minecraftVersion, "loader" to property("loader_version"), "java" to java.toString(), "namespace" to namespace)
		inputs.properties(values)
		filesMatching(listOf("fabric.mod.json", "zenthra.mixins.json")) { expand(values) }
	}
	withType<JavaCompile>().configureEach {
		options.release = java
		options.encoding = "UTF-8"
	}
	test { useJUnitPlatform() }
	withType<Jar>().configureEach { from(rootProject.file("../LICENSE")) { rename { "LICENSE_zenthra" } } }
}
