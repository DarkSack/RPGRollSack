plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.6.0"

base.archivesName.set("RPGRoll-Combat")

dependencies {
    // Stamina y estados, si están instalados (softdepend). Cada uno se toca desde una sola clase puente.
    compileOnly(project(":extras"))
    compileOnly(project(":effects"))
    // Magic: solo para no pisar sus hechizos de clic izquierdo con el báculo (MagicBridge).
    compileOnly(project(":magic"))
    compileOnly("me.clip:placeholderapi:2.11.5")
    testImplementation(project(":extras"))
    testImplementation(project(":effects"))
    testImplementation(project(":magic"))
}
