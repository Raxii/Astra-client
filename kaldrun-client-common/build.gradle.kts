plugins {
    `java-library`
}

version = providers.gradleProperty("client_version").get()

repositories {
    mavenCentral()
}

dependencies {
    // La aporta Minecraft en tiempo de ejecución.
    compileOnly(libs.gson)
    testImplementation(libs.gson)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

// Java 17: Minecraft 1.20.1 se ejecuta con esa versión y usará este mismo módulo.
tasks.withType<JavaCompile>().configureEach {
    options.release = 17
}

// Modelos y metadatos de los cosméticos. Las vistas previas sólo las usa el launcher.
tasks.processResources {
    from(rootProject.file("kaldrun-cosmetic-engine/cosmetics")) {
        into("kaldrun/cosmetics")
        exclude("**/*.png")
    }
}
