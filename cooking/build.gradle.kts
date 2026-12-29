plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.8.0"

base.archivesName.set("RPGRoll-Cooking")

dependencies {
    // Sed, stamina y efectos, si están instalados (softdepend). Cada uno se toca desde una sola clase puente.
    compileOnly(project(":extras"))
    compileOnly(project(":effects"))
    // La estación del año, para los cultivos.
    compileOnly(project(":seasons"))
    // Cambiar de especialidad se cobra por Vault, si lo hay.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    testImplementation(project(":extras"))
    testImplementation(project(":effects"))
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0") // en el servidor viene con Paper
}

// Un mundo simulado por plato: con los 512 MB de fábrica no caben en un solo proceso.
tasks.test { maxHeapSize = "1g" }
