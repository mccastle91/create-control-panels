plugins {
    id("net.neoforged.moddev.legacyforge")
}

val modId = property("mod.id") as String
val mcVersion = sc.current.version

version = "${property("mod.version")}+$mcVersion"
group = property("mod.group") as String
base.archivesName = "$modId-forge"

// 1.20.1 ships on Java 17: compiling the shared tree at release 17 also keeps
// newer-only language features out of code that both builds share
java {
    withSourcesJar()
    toolchain.languageVersion = JavaLanguageVersion.of(17)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 17
}

// Per-version data (1.20.1 uses plural data folder names and the older
// recipe result format) and mod metadata
sourceSets.main {
    resources.srcDir(rootProject.file("src/versioned/$mcVersion/resources"))
}

repositories {
    maven("https://maven.createmod.net") { name = "Create" }        // Create, Ponder, Flywheel
    maven("https://maven.ithundxr.dev/mirror") { name = "Registrate" }
    maven("https://maven.blamejared.com") { name = "JEI" }
    maven("https://maven.squiddev.cc") {
        name = "CC: Tweaked"
        content { includeGroup("cc.tweaked") }
    }
    maven("https://api.modrinth.com/maven") {
        name = "Modrinth"
        content { includeGroup("maven.modrinth") }
    }
    maven("https://cursemaven.com") {
        name = "Curse Maven"
        content { includeGroup("curse.maven") }
    }
    maven("https://thedarkcolour.github.io/KotlinForForge/") {
        name = "Kotlin for Forge"
        content { includeGroup("thedarkcolour") }
    }
    maven("https://maven.theillusivec4.top/") {
        name = "Curios"
        content { includeGroup("top.theillusivec4.curios") }
    }
    maven("https://maven.valkyrienskies.org") {
        name = "Valkyrien Skies"
        content {
            includeGroup("org.valkyrienskies")
            includeGroup("org.valkyrienskies.core")
        }
    }
}

dependencies {
    // Mod jars on 1.20.1 are published in SRG names; mod* configurations remap
    // them to the Mojang names we compile against. They are not transitive.
    modImplementation("com.simibubi.create:create-$mcVersion:${property("deps.create")}:slim") { isTransitive = false }
    modImplementation("net.createmod.ponder:Ponder-Forge-$mcVersion:${property("deps.ponder")}")
    modCompileOnly("dev.engine-room.flywheel:flywheel-forge-api-$mcVersion:${property("deps.flywheel")}")
    modRuntimeOnly("dev.engine-room.flywheel:flywheel-forge-$mcVersion:${property("deps.flywheel")}")
    modImplementation("com.tterrag.registrate:Registrate:${property("deps.registrate")}")
    jarJar("com.tterrag.registrate:Registrate") {
        version {
            strictly("[MC1.20-1.3.3,MC1.21)")
            prefer(property("deps.registrate") as String)
        }
    }
    // JEI is optional: compile against its API, run the full mod in dev only
    modCompileOnly("mezz.jei:jei-$mcVersion-common-api:${property("deps.jei")}")
    modCompileOnly("mezz.jei:jei-$mcVersion-forge-api:${property("deps.jei")}")
    modRuntimeOnly("mezz.jei:jei-$mcVersion-forge:${property("deps.jei")}")
    // CC: Tweaked is optional: compile against its API, run the full mod in dev only
    modCompileOnly("cc.tweaked:cc-tweaked-$mcVersion-forge-api:${property("deps.cct")}")
    compileOnly("cc.tweaked:cc-tweaked-$mcVersion-core-api:${property("deps.cct")}")
    modRuntimeOnly("cc.tweaked:cc-tweaked-$mcVersion-forge:${property("deps.cct")}")
    // Valkyrien Skies is optional (see compat/valkyrienskies): compiled against the mod, which
    // publishes no API jar of its own, and against the API of its core
    modCompileOnly("org.valkyrienskies:valkyrienskies-120-forge:${property("deps.valkyrienskies")}") { isTransitive = false }
    compileOnly("org.valkyrienskies.core:api:${property("deps.vscore")}") { isTransitive = false }
    // the core API's box type, for finding the ships near a console
    compileOnly("org.joml:joml-primitives:1.10.0")
    // Curios is optional (the Key Ring's slot, see compat/curios): compiled against its API;
    // add -Pcurios to runClient or runGametest to have it in the dev runtime
    modCompileOnly("top.theillusivec4.curios:curios-forge:${property("deps.curios")}:api") { isTransitive = false }
    if (providers.gradleProperty("curios").isPresent)
        modRuntimeOnly("top.theillusivec4.curios:curios-forge:${property("deps.curios")}") { isTransitive = false }
    // Drive-By-Wire (wires on Valkyrien Skies ships) is optional: compiled against the mod itself,
    // which publishes no API jar (see compat/drivebywire)
    modCompileOnly("curse.maven:drive-by-wire-1192722:${property("deps.drivebywire")}") { isTransitive = false }
    // It needs Kotlin for Forge and runs a physics engine, so it only joins the dev runtime
    // when asked for: add -Pships to runClient or runGametest (see ShipGameTests)
    if (providers.gradleProperty("ships").isPresent) {
        modRuntimeOnly("org.valkyrienskies:valkyrienskies-120-forge:${property("deps.valkyrienskies")}") { isTransitive = false }
        runtimeOnly("thedarkcolour:kotlinforforge:${property("deps.kotlinforforge")}")
        // Valkyrien Skies alone has no way to make a ship: Eureka's ship helm adds one. Clockwork
        // is left out: it brings game tests of its own that Forge registers in any dev runtime,
        // client included, and they fail there and stop the game from starting
        modRuntimeOnly("maven.modrinth:eureka:${property("deps.eureka")}") { isTransitive = false }
        // -PoldWires swaps in Drive-By-Wire 0.1.0, whose channel interface is the older one
        if (providers.gradleProperty("oldWires").isPresent)
            modRuntimeOnly("maven.modrinth:drive-by-wire:${property("deps.drivebywire_old")}") { isTransitive = false }
        else
            modRuntimeOnly("curse.maven:drive-by-wire-1192722:${property("deps.drivebywire")}") { isTransitive = false }
    }
    // Create's mixins need MixinExtras at runtime; its release jar bundles it
    compileOnly(annotationProcessor("io.github.llamalad7:mixinextras-common:${property("deps.mixinextras")}")!!)
    implementation("io.github.llamalad7:mixinextras-forge:${property("deps.mixinextras")}")
}

legacyForge {
    version = "$mcVersion-${property("deps.forge")}"

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        register("client") {
            client()
            gameDirectory = rootProject.file("run/$mcVersion/client")
        }
        register("server") {
            server()
            programArgument("--nogui")
            gameDirectory = rootProject.file("run/$mcVersion/server")
        }
        register("gametest") {
            type = "gameTestServer"
            systemProperty("forge.enabledGameTestNamespaces", modId)
            gameDirectory = rootProject.file("run/$mcVersion/gametest")
        }
    }
}

// Unit tests run on the 1.21.1 target only (inside FML there); behaviour on
// 1.20.1 is covered by the game tests, which run against this target too
tasks.named("compileTestJava") { enabled = false }
tasks.named("test") { enabled = false }

val resourceProps = mapOf(
    "mod_id" to modId,
    "mod_name" to property("mod.name"),
    "mod_version" to property("mod.version"),
    "mod_authors" to property("mod.authors"),
    "mod_license" to property("mod.license"),
    "mc_compat" to property("mod.mc_compat"),
    "create_min" to property("deps.create_min"),
)

tasks.processResources {
    exclude("META-INF/neoforge.mods.toml")
    inputs.properties(resourceProps)
    filesMatching("META-INF/mods.toml") { expand(resourceProps) }
}

tasks.named("createMinecraftArtifacts") {
    dependsOn("stonecutterGenerate")
}
