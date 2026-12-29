plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.5.0"

base.archivesName.set("RPGRoll-Cooking")

dependencies {
    // Sed, stamina y efectos, si están instalados (softdepend). Cada uno se toca desde una sola clase puente.
    compileOnly(project(":extras"))
    compileOnly(project(":effects"))
    testImplementation(project(":extras"))
    testImplementation(project(":effects"))
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0") // en el servidor viene con Paper
}
