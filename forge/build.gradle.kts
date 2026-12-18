//@file:Suppress("PropertyName", "UnstableApiUsage")

plugins {
    alias(libs.plugins.shadow)
}

architectury {
    platformSetupLoomIde()
    forge()
}

val modId: String = rootProject.property("mod_id").toString()
loom {
    accessWidenerPath.set(project(":common").loom.accessWidenerPath)

    forge {
        convertAccessWideners.set(true)
        extraAccessWideners.add(loom.accessWidenerPath.get().asFile.name)
    }
}

sourceSets {
    main {
        resources {
            srcDir("src/generated/resources")
        }
    }
}

/**
 * @see: https://docs.gradle.org/current/userguide/migrating_from_groovy_to_kotlin_dsl.html
 * */
val common: Configuration by configurations.creating
val shadowCommon: Configuration by configurations.creating // Don't use shadow from the shadow plugin because we don't want IDEA to index this.

configurations {
    compileClasspath {
        extendsFrom(common)
    }
    runtimeClasspath {
        extendsFrom(common)
    }
    named("developmentForge") {
        extendsFrom(common)
    }
    forgeRuntimeLibrary {
        extendsFrom(shadow.get())
    }
}

repositories {
    maven {
        name = "Kotlin for Forge"
        url = uri("https://thedarkcolour.github.io/KotlinForForge/")
    }
}

dependencies {
    forge(libs.forge)
//    modImplementation(libs.architectury.forge)
    common(project(":common", configuration = "namedElements")) { isTransitive = false }
    shadowCommon(project(":common", configuration = "transformProductionForge")) { isTransitive = false }
    implementation(libs.kotlinforforge)

    shadow(libs.jel)
    shadow(libs.bundles.phcss)
    shadow(libs.bundles.koin)
    shadow(libs.luajksp.annotations)
    shadow("io.github.pdvrieze.xmlutil:core-jvm:${libs.versions.serialization.xml.get()}") { isTransitive = false }

//        shadow(libs.luna)

//        shadow(group = "none", name = "OC-LuaJ", version = "20220907.1", ext = "jar")
    shadow(group = "none", name = "OC-JNLua", version = "20230530.0", ext = "jar")
//        shadow(group = "none", name = "OC-JNLua-Natives", version = "20220928.1", ext = "jar")

    shadow(libs.bundles.luaj)

    shadow(libs.bundles.serialization) {
        isTransitive = false
    }
    forgeRuntimeLibrary(libs.bundles.serialization) { // should be provided by kff, but oh well
//        isTransitive = false
    }
    forgeRuntimeLibrary(libs.kotlin.reflect)
    // Dev only : run alongside Aincrad Market to test the Col integration.
    // Só o jar mais novo do mercado: a pasta guarda as versões antigas e carregar todas quebra o jogo de teste.
    rootProject.file("../aincrad_market/build/libs").listFiles { f -> f.name.endsWith(".jar") }
        ?.maxByOrNull { it.lastModified() }?.let { modRuntimeOnly(files(it)) }
    // Dev only, com -PwithEpicFight: o Epic Fight da pasta de mods do jogo, para testar a barra de estamina.
    if (project.hasProperty("withEpicFight")) {
        File(System.getenv("APPDATA") ?: "", ".minecraft/mods").listFiles { f -> f.name.startsWith("epic-fight-") && f.name.endsWith(".jar") }
            ?.maxByOrNull { it.lastModified() }?.let { modRuntimeOnly(files(it)) }
    }
    // Dev only, com -PwithArcana: o Epic Arcana (e o Curios, que ele exige) da pasta de mods do jogo.
    if (project.hasProperty("withArcana")) {
        listOf("Epic Arcana", "curios-forge").forEach { prefix ->
            File(System.getenv("APPDATA") ?: "", ".minecraft/mods").listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".jar") }
                ?.maxByOrNull { it.lastModified() }?.let { modRuntimeOnly(files(it)) }
        }
    }
    // Dev only, com -PwithColony: MineColonies (e o que ele exige) e o MCA da pasta de mods do jogo.
    if (project.hasProperty("withColony")) {
        listOf("minecolonies-", "structurize-", "blockui-", "domum_ornamentum-").forEach { prefix ->
            File(System.getenv("APPDATA") ?: "", ".minecraft/mods").listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".jar") }
                ?.maxByOrNull { it.lastModified() }?.let { modRuntimeOnly(files(it)) }
        }
        // O jar do MCA traz também a parte Fabric, que o Loom não aceita: usa a cópia sem ela em build/devmods
        // (feita tirando fabric.mod.json e os fabric-*.json do jar original).
        file("build/devmods/minecraft-comes-alive-dev.jar").takeIf { it.exists() }?.let { modRuntimeOnly(files(it)) }
        // O MineColonies usa MixinExtras, que o jogo de verdade já traz no Forge, mas o ambiente de teste não.
        forgeRuntimeLibrary("io.github.llamalad7:mixinextras-common:0.4.1")
        modRuntimeOnly("io.github.llamalad7:mixinextras-forge:0.4.1")
    }
    forgeRuntimeLibrary(libs.bundles.coroutines)
    forgeRuntimeLibrary(libs.bundles.koin)
    forgeRuntimeLibrary(libs.bundles.luaj)
    forgeRuntimeLibrary(libs.jel)
    forgeRuntimeLibrary(libs.luajksp.annotations)
    forgeRuntimeLibrary(libs.bundles.phcss)
    forgeRuntimeLibrary(libs.bundles.serialization.xml)
    shadow(libs.bundles.serialization.xml) {
        isTransitive = false
    }

    /*modApi(libs.bundles.ftb.forge) {
        isTransitive = false
    }*/

//    implementation(group = "none", name = "OC-LuaJ", version = "20220907.1", ext = "jar")
//    implementation(group = "none", name = "OC-JNLua", version = "20230530.0", ext = "jar")
//    jarJar(group = "none", name = "OC-JNLua-Natives", version = "20220928.1", ext = "jar")
    /*minecraftEmbed(group = "none", name = "OC-JNLua-Natives", version = "20220928.1"*//*, ext = "jar"*//*) {
        jarJar.ranged(this, "[20220928.1,20240101.0)")
    }*/
//    modApi("dev.ftb.mods:ftb-library-forge:${property("ftb_library_version")}") { isTransitive = false }
//    modApi("dev.ftb.mods:ftb-teams-fabric:${property("ftb_teams_version")}") { isTransitive = false }

    /*minecraftEmbed("com.github.wagyourtail.luaj:luaj-jse:05e2b7d76a") {
        jarJar.ranged(this, "05e2b7d76a")
    }

    // TODO : take out what we don't actually need
    minecraftEmbed("be.bluexin.jel:gnu-jel:2.1.3") {
        jarJar.ranged(this, "[2.1,3)")
    }
    minecraftEmbed("com.helger:ph-css:6.5.0") {
        exclude(group = "com.google.code.findbugs")
        jarJar.ranged(this, "[6.5,7)")
    }
    minecraftEmbed("com.helger.commons:ph-commons:10.1.6") {
        exclude(group = "com.google.code.findbugs")
        jarJar.ranged(this, "[10.1,11)")
    }
    minecraftEmbed("org.slf4j:slf4j-api:1.7.36") { // is this one really necessary ?
        jarJar.ranged(this, "[1.7,2)")
    }
    val serialization_xml_version: String by project
    // TODO : maybe the next two can be changed to range
    minecraftEmbed("io.github.pdvrieze.xmlutil:core-jvm:$serialization_xml_version") {
        jarJar.pin(this, serialization_xml_version)
    }
    minecraftEmbed("io.github.pdvrieze.xmlutil:core-jvm:$serialization_xml_version") {
        jarJar.pin(this, serialization_xml_version)
    }*/
}

components.named<AdhocComponentWithVariants>("java") {
    withVariantsFromConfiguration(configurations["shadowRuntimeElements"]) {
        skip()
    }
}

tasks {
    runClient {
        if (project.hasProperty("selftest")) jvmArgs("-Daincradui.selftest=true")
        if (project.hasProperty("stay")) jvmArgs("-Daincradui.selftest.stay=true")
        if (project.hasProperty("socialShot")) jvmArgs("-Daincradui.selftest.social=true")
        if (project.hasProperty("spawnCheck")) jvmArgs("-Daincradui.selftest.spawns=true")
        if (project.hasProperty("builderShot")) jvmArgs("-Daincradui.selftest.social=true", "-Daincradui.selftest.builders=true")
        classpath += project.files(File(projectDir, "build/classes/kotlin/main"))
    }
    runServer {
        classpath += project.files(File(projectDir, "build/classes/kotlin/main"))
    }

    processResources {
        inputs.property("version", project.version)
        duplicatesStrategy = DuplicatesStrategy.INCLUDE

        filesMatching("META-INF/mods.toml") {
            expand("version" to project.version)
        }
    }

    shadowJar {
        exclude("fabric.mod.json")
        exclude("architectury.common.json")
        configurations = listOf(project.configurations["shadowCommon"], project.configurations["shadow"])
        dependencies {
            exclude(dependency("org.jetbrains.kotlin:.*"))
            exclude(dependency("org.jetbrains.kotlinx:.*"))
            exclude(dependency("org.slf4j:.*"))
            exclude(dependency("org.jetbrains:annotations"))
            exclude(dependency("org.apache.commons:commons-lang3"))
            exclude(dependency("org.apache.commons:commons-compress"))
            exclude(dependency("commons-io:.*"))
            exclude(dependency("commons-codec:.*"))
            exclude(dependency("commons-logging:.*"))
            exclude(dependency("com.google.code.findbugs:.*"))
        }
        mergeServiceFiles()
        archiveClassifier.set("dev-shadow")
    }

    remapJar {
        inputFile.set(shadowJar.flatMap { it.archiveFile })
        dependsOn(shadowJar)
        archiveClassifier.set("forge")
    }

    jar {
        archiveClassifier.set("dev")
    }

    sourcesJar {
        val commonSources = project(":common").tasks.getByName<Jar>("sourcesJar")
        dependsOn(commonSources)
        from(commonSources.archiveFile.map { zipTree(it) })
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }

    publishing {
        publications {
            create<MavenPublication>("mavenForge") {
                artifactId = "${rootProject.property("group")}-${project.name}"
//                from(javaComponent)
            }
        }

        // See https://docs.gradle.org/current/userguide/publishing_maven.html for information on how to set up publishing.
        repositories {
            // Add repositories to publish to here.
        }
    }
}
