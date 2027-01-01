plugins {
    alias(libs.plugins.loom)
}

// La configuración común a todas las versiones está en el build.gradle.kts raíz.
extra["minecraftVersion"] = libs.versions.minecraft.v263.get()
extra["javaVersion"] = 25
extra["fontSize"] = 9.0

dependencies {
    minecraft(libs.minecraft.v263)
    implementation(libs.fabric.loader)
    implementation(libs.fabric.api.v263)
}
