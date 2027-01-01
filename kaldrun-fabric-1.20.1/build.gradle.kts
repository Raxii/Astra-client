plugins {
    alias(libs.plugins.loom.remap)
}

// La configuración común a todas las versiones está en el build.gradle.kts raíz.
extra["minecraftVersion"] = libs.versions.minecraft.v1201.get()
extra["javaVersion"] = 17
// Esta versión mide el tamaño por la altura de línea y no por el cuadratín: 9 × 1,21.
extra["fontSize"] = 10.9
extra["classic"] = true

dependencies {
    minecraft(libs.minecraft.v1201)
    mappings(loom.officialMojangMappings())
    modImplementation(libs.fabric.loader)
    modImplementation(libs.fabric.api.v1201)
}
