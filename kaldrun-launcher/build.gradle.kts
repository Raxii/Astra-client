plugins {
    application
}

version = providers.gradleProperty("launcher_version").get()

repositories {
    mavenCentral()
}

dependencies {
    // Sólo se publica para Windows x64. Se declara el clasificador a mano y sin
    // transitivas para no arrastrar los JAR vacíos de otras plataformas.
    for (module in listOf(libs.javafx.base, libs.javafx.graphics, libs.javafx.controls)) {
        implementation(variantOf(module) { classifier("win") }) { isTransitive = false }
    }

    // JSON de configuración y de los metadatos de Mojang y Fabric.
    implementation(libs.gson)
    // Consultas a Windows: tema, ventanas y tarjeta gráfica; Java 21 no ofrece acceso estable a funciones nativas.
    implementation(libs.jna)
    implementation(libs.jna.platform)

    // Las imágenes de Modrinth son WebP, que ni Java ni JavaFX saben leer.
    runtimeOnly(libs.imageio.webp)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

tasks.processResources {
    // La pantalla Cosméticos usa los mismos datos que el cliente.
    val screens = "kaldrun/launcher/ui"
    from(rootProject.file("kaldrun-cosmetic-engine/cosmetics")) {
        include("*/cosmetic.json", "*/preview.png")
        into("$screens/cosmetics")
    }
    from(rootProject.file("kaldrun-client-common/src/main/resources/kaldrun/emotes.json")) { into(screens) }
    from(rootProject.file("kaldrun-client-common/src/main/resources/kaldrun/graphics.json")) { into("kaldrun/launcher/performance") }
    from(rootProject.file("kaldrun-fabric-shared/src/main/resources/assets/kaldrun/lang/es_es.json")) {
        into(screens)
        rename { "client-texts.json" }
    }
    val values = mapOf(
        "productName" to providers.gradleProperty("product_name").get(),
        "productDir" to providers.gradleProperty("product_dir").get(),
        "launcherVersion" to version.toString(),
        "fabricLoader" to libs.versions.fabric.loader.get(),
    )
    inputs.properties(values)
    filesMatching("**/build-info.properties") { expand(values) }
}

application {
    mainModule = "kaldrun.launcher"
    mainClass = "kaldrun.launcher.Main"
    // UsePerfData crearía ficheros en %TEMP%\hsperfdata_*, fuera de nuestra carpeta.
    applicationDefaultJvmArgs = listOf("-XX:-UsePerfData", "-Xmx256m", "-XX:+UseSerialGC")
}

// Los JAR del cliente se entregan junto al launcher, que no depende de su código.
val clientProjects = listOf(":kaldrun-fabric-26.3", ":kaldrun-fabric-1.21.11", ":kaldrun-fabric-1.21.1", ":kaldrun-fabric-1.20.1")
clientProjects.forEach { evaluationDependsOn(it) }
fun clientTask(path: String, remapped: String, plain: String) =
    "$path:" + if (project(path).pluginManager.hasPlugin("net.fabricmc.fabric-loom-remap")) remapped else plain
val clientJars = tasks.register<Sync>("clientJars") {
    clientProjects.forEach { from(project(it).tasks.named(clientTask(it, "remapJar", "jar").substringAfterLast(":"))) }
    into(layout.buildDirectory.dir("client"))
}

distributions.main {
    contents { from(clientJars) { into("client") } }
}

// En desarrollo los datos van a build/, nunca al %LOCALAPPDATA% real.
val devData = layout.buildDirectory.dir("dev-localappdata")

tasks.named<JavaExec>("run") {
    dependsOn(clientJars)
    val dir = devData.get().asFile
    systemProperty("kaldrun.client.dir", layout.buildDirectory.dir("client").get().asFile.absolutePath)
    environment("LOCALAPPDATA", dir.absolutePath)
    doFirst { dir.mkdirs() }
}

tasks.test {
    // Carpeta de datos nueva en cada ejecución, lejos del %LOCALAPPDATA% real.
    val data = layout.buildDirectory.dir("test-localappdata").get().asFile
    environment("LOCALAPPDATA", data.absolutePath)
    doFirst {
        data.deleteRecursively()
        data.mkdirs()
    }
    systemProperty("javafx.cachedir", layout.buildDirectory.dir("javafx-test-cache").get().asFile.absolutePath)
    systemProperty("jna.tmpdir", temporaryDir.absolutePath)
    systemProperty("kaldrun.client.dir", layout.buildDirectory.dir("client").get().asFile.absolutePath)
    systemProperty("kaldrun.snapshotDir", layout.buildDirectory.dir("snapshots").get().asFile.absolutePath)
}

// Genera installer/kaldrun.ico a partir del isotipo. Sólo hace falta si cambia.
tasks.register<JavaExec>("appIcon") {
    group = "build"
    description = "Dibuja el icono de Windows"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "kaldrun.launcher.ui.AppIcon"
    systemProperty("javafx.cachedir", layout.buildDirectory.dir("javafx-test-cache").get().asFile.absolutePath)
    args(rootProject.file("installer/kaldrun.ico").absolutePath)
}

// Recorre el Hub contra el Modrinth real en build/hub-check: busca, instala, actualiza, vuelve atrás y trabaja sin red.
tasks.register<JavaExec>("hubCheck") {
    group = "verification"
    description = "Comprueba el Hub con contenido real de Modrinth"
    dependsOn(clientJars)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "kaldrun.launcher.content.HubCheck"
    jvmArgs("-Dstdout.encoding=UTF-8")
    val dir = layout.buildDirectory.dir("hub-check").get().asFile
    environment("LOCALAPPDATA", dir.absolutePath)
    systemProperty("kaldrun.client.dir", layout.buildDirectory.dir("client").get().asFile.absolutePath)
    doFirst {
        dir.deleteRecursively()
        dir.mkdirs()
    }
}

// Comprobación manual contra los servicios reales de Mojang, Fabric y Adoptium. Descarga cientos de MB y
// abre el juego unos segundos, así que no forma parte de "build". Uso:
//   gradlew :kaldrun-launcher:gameCheck --args="metadata"       todas las versiones, sin descargar el juego
//   gradlew :kaldrun-launcher:gameCheck --args="run 1.21.1"     instala e inicia esas versiones
//   gradlew :kaldrun-launcher:gameCheck --args="shots 1.21.1"   captura HUD, menús, cosméticos y emotes
//   gradlew :kaldrun-launcher:gameCheck --args="mods 1.21.1 26.3" las abre con todas las optimizaciones, y la primera con Iris
//   gradlew :kaldrun-launcher:gameCheck --args="bench 1.21.1 3"   mide seis configuraciones, tres veces cada una
//   gradlew :kaldrun-launcher:gameCheck --args="detach 1.8.9"   la deja abierta y termina; ciérrala a mano
tasks.register<JavaExec>("gameCheck") {
    group = "verification"
    description = "Instala e inicia versiones reales de Minecraft en build/game-check"
    dependsOn(clientJars)
    clientProjects.forEach { dependsOn(clientTask(it, "remapDevtoolsJar", "devtoolsJar")) }
    systemProperty("kaldrun.devtools.root", rootDir.absolutePath)
    systemProperty("kaldrun.shots", layout.buildDirectory.dir("game-shots").get().asFile.absolutePath)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "kaldrun.launcher.game.GameCheck"
    jvmArgs("-Dstdout.encoding=UTF-8")
    systemProperty("kaldrun.bench", layout.buildDirectory.dir("bench").get().asFile.absolutePath)
    val dir = layout.buildDirectory.dir("game-check").get().asFile
    environment("LOCALAPPDATA", dir.absolutePath)
    systemProperty("kaldrun.client.dir", layout.buildDirectory.dir("client").get().asFile.absolutePath)
    doFirst { dir.mkdirs() }
}
