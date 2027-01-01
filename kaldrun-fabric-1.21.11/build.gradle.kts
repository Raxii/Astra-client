plugins {
    alias(libs.plugins.loom.remap)
}

// La configuración común a todas las versiones está en el build.gradle.kts raíz.
extra["minecraftVersion"] = libs.versions.minecraft.v12111.get()
extra["javaVersion"] = 21
extra["fontSize"] = 9.0

dependencies {
    minecraft(libs.minecraft.v12111)
    mappings(loom.officialMojangMappings())
    modImplementation(libs.fabric.loader)
    modImplementation(libs.fabric.api.v12111)
}
