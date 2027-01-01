pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        gradlePluginPortal()
    }
}

rootProject.name = "kaldrun-client"

include("kaldrun-launcher")
include("kaldrun-client-common")
include("kaldrun-fabric-26.3")
include("kaldrun-fabric-1.21.11")
include("kaldrun-fabric-1.21.1")
include("kaldrun-fabric-1.20.1")
