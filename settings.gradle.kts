pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Step0"
include(":app")
// Solo para las pruebas en el emulador: imita las pantallas de Instagram. No va dentro de Step0.
include(":instagram-de-pega")
project(":instagram-de-pega").projectDir = file("pruebas/instagram-de-pega")
