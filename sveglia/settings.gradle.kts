// SVEGLIA-X (27/12/2026, richiesta Daniel: APK a parte per il suo cellulare e quello del fratello). Progetto Gradle a parte come stampa/: non tocca il robot.
// Si compila con: gradle -p sveglia assembleRelease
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
rootProject.name = "sveglia-x"
