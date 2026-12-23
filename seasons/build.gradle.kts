plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.10"

base.archivesName.set("RPGRoll-Seasons")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common).
    // :core es para el framework de GUIs compartido (InventoryGUI/ItemBuilder).

    // Tests necesitan las clases reales de :common (RPGContent/ContentManager) en el classpath.

    // Integraciones blandas (softdepend en plugin.yml, chequeadas en runtime):
    // clima/eventos pueden disparar partículas/sonidos de RPGRoll-FX, aplicar
    // efectos de estado de RPGRoll-Effects, y hacer spawnear mobs/jefes de
    // temporada reusando definiciones de RPGRoll-Mobs.
    compileOnly(project(":fx"))
    compileOnly(project(":effects"))
    compileOnly(project(":mobs"))

    // El mockito 5.15.2 de rpgroll.plugin-conventions no puede simular interfaces de Bukkit en el JDK 25
    // (ver dungeons/build.gradle.kts).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
}
