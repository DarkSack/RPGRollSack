plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.15"

base.archivesName.set("RPGRoll-Fishing")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common).
    // :core es para RPGRollAPI (nivel del jugador) y el framework de GUIs compartido.

    // compileOnly no se propaga al source set de test (:api/:common ya los aporta
    // rpgroll.addon-conventions; :core hace falta declararlo acá).

    // Integraciones blandas (softdepend en plugin.yml, chequeadas en runtime):
    // capturas pueden disparar partículas/sonidos de RPGRoll-FX, aplicar efectos
    // de estado de RPGRoll-Effects (ej. una anguila eléctrica que aturde), y las
    // condiciones de especie pueden filtrar por la estación real de RPGRoll-Seasons.
    compileOnly(project(":fx"))
    compileOnly(project(":effects"))
    compileOnly(project(":seasons"))

    // Registro del pack de modelos de fábrica (softdepend; ver registerPack()).
    compileOnly(project(":sackresourcepack"))

    // El mockito 5.15.2 de rpgroll.plugin-conventions no puede simular interfaces de Bukkit en el JDK 25
    // (ver dungeons/build.gradle.kts).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
}
