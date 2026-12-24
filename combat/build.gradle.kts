plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.0.2"

base.archivesName.set("RPGRoll-Combat")

dependencies {
    // Stamina y estados, si están instalados (softdepend). Cada uno se toca desde una sola clase puente.
    compileOnly(project(":extras"))
    compileOnly(project(":effects"))
    // Magic: solo para no pisar sus hechizos de clic izquierdo con el báculo (MagicBridge).
    compileOnly(project(":magic"))
    // FreeMinecraftModels: solo para golpear a las criaturas que esconde tras su modelo (ModelsBridge).
    compileOnly("com.magmaguy:FreeMinecraftModels:2.12.3") {
        isTransitive = false
    }
    compileOnly("me.clip:placeholderapi:2.11.5")
    testImplementation(project(":extras"))
    testImplementation(project(":effects"))
    testImplementation(project(":magic"))
}

repositories {
    maven("https://repo.magmaguy.com/releases")
}
