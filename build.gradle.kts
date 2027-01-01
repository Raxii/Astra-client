plugins {
    alias(libs.plugins.loom) apply false
    alias(libs.plugins.loom.remap) apply false
}

subprojects {
    group = "kaldrun"

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:all,-processing,-classfile,-this-escape")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        testLogging { events("failed", "skipped") }
    }

    // Todos los JAR propios incluyen la licencia MIT.
    tasks.withType<Jar>().configureEach {
        from(rootProject.file("LICENSE"))
    }
}

// Módulos Fabric: cada uno compila kaldrun-fabric-shared contra su versión de Minecraft y su
// Java. Lo que dependa de una API que cambió entre versiones va en el src/ de cada módulo.
configure(subprojects.filter { it.name.startsWith("kaldrun-fabric-") }) {
    version = providers.gradleProperty("client_version").get()

    afterEvaluate {
        val minecraftVersion = extra["minecraftVersion"] as String
        val javaVersion = extra["javaVersion"] as Int
        val fontSize = extra["fontSize"] as Double
        val shared = rootProject.file("kaldrun-fabric-shared/src/main")
        // Dibujo, teclado y modelos como eran antes de Minecraft 1.21.2.
        val classic = extra.has("classic")
        // Hasta 1.21.11 Minecraft está ofuscado y el JAR se traduce a los nombres con los que se ejecuta.
        val obfuscated = pluginManager.hasPlugin("net.fabricmc.fabric-loom-remap")

        extensions.configure<BasePluginExtension> {
            archivesName = "kaldrun-fabric-mc$minecraftVersion"
        }
        val sourceSets = extensions.getByType<SourceSetContainer>()
        val main = sourceSets.named("main") {
            java.srcDir(shared.resolve("java"))
            resources.srcDir(shared.resolve("resources"))
            if (obfuscated) { // nombres, teclado y dibujo anteriores a Minecraft 26
                java.srcDir(shared.resolveSibling("pre26/java"))
            }
            if (classic) {
                java.srcDir(shared.resolveSibling("classic/java"))
            }
        }
        // Mod de desarrollo para capturas y mediciones. Va en un JAR aparte que nunca se distribuye.
        val devtools = sourceSets.create("devtools") {
            val source = rootProject.file("kaldrun-fabric-shared/src/devtools")
            java.srcDir(source.resolve("java"))
            resources.srcDir(source.resolve("resources"))
            if (obfuscated) {
                java.srcDir(source.resolveSibling("devtools-pre26/java"))
            }
            compileClasspath += main.get().compileClasspath + main.get().output
        }
        val devtoolsJar = tasks.register<Jar>("devtoolsJar") {
            from(devtools.output)
            archiveClassifier = if (obfuscated) "devtools-named" else "devtools"
            destinationDirectory = layout.buildDirectory.dir("devtools")
        }
        if (obfuscated) tasks.register<net.fabricmc.loom.task.RemapJarTask>("remapDevtoolsJar") {
            inputFile = devtoolsJar.flatMap { it.archiveFile }
            archiveClassifier = "devtools"
            destinationDirectory = layout.buildDirectory.dir("devtools")
            classpath.from(main.get().compileClasspath)
            addNestedDependencies = false
        }
        dependencies {
            "implementation"(project(":kaldrun-client-common"))
            // Se incluye dentro del JAR del mod para distribuir un solo archivo.
            "include"(project(":kaldrun-client-common"))
        }
        tasks.withType<JavaCompile>().configureEach {
            options.release = javaVersion
        }
        tasks.named<ProcessResources>("processResources") {
            val values = mapOf(
                "version" to version.toString(),
                "name" to providers.gradleProperty("product_name").get(),
                "minecraft" to minecraftVersion,
                "java" to javaVersion,
                "fontSize" to fontSize,
                "loader" to rootProject.libs.versions.fabric.loader.get(),
            )
            inputs.properties(values)
            filesMatching(listOf("fabric.mod.json", "assets/kaldrun/font/*.json")) { expand(values) }
            // Mismas tipografías que el launcher. Minecraft exige nombres en minúsculas.
            from(rootProject.file("kaldrun-launcher/src/main/resources/kaldrun/launcher/ui/fonts")) {
                include("Inter-Regular.ttf", "Inter-SemiBold.ttf", "OFL-Inter.txt")
                into("assets/kaldrun/font")
                rename("Inter-Regular.ttf", "inter.ttf")
                rename("Inter-SemiBold.ttf", "inter_semibold.ttf")
                rename("OFL-Inter.txt", "ofl-inter.txt")
            }
            // Minecraft usa inglés en los idiomas que falten: el español sirve también para América.
            for (variant in listOf("es_ar", "es_cl", "es_ec", "es_mx", "es_uy", "es_ve")) {
                from(shared.resolve("resources/assets/kaldrun/lang/es_es.json")) {
                    into("assets/kaldrun/lang")
                    rename { "$variant.json" }
                }
            }
        }
    }
}
