plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.2.0"

base.archivesName.set("RPGRoll-Combat")

dependencies {
    // Stamina y estados, si están instalados (softdepend). Cada uno se toca desde una sola clase puente.
    compileOnly(project(":extras"))
    compileOnly(project(":effects"))
    testImplementation(project(":extras"))
    testImplementation(project(":effects"))
}
