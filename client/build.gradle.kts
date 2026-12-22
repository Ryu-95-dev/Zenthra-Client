plugins {
	id("dev.kikugie.loom-back-compat")
}

val minecraftVersion = sc.current.version
val java = if (sc.current.parsed >= "26.1") 25 else 21
fun property(name: String) = providers.gradleProperty(name).orNull ?: project.property(name) as String

version = "${property("mod_version")}+$minecraftVersion"
base.archivesName = "zenthra-client"

loom {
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

tasks {
	// fabric.mod.json lives with the client code: the mod does nothing on a server.
	named<ProcessResources>("processClientResources") {
		val values = mapOf("version" to version.toString(), "minecraft" to minecraftVersion, "loader" to property("loader_version"), "java" to java.toString())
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
