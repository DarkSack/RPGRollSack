plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.2.3"

base.archivesName.set("RPGRoll-Traps")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common),
    // pero este addon también usa InventoryGUI/ItemBuilder (framework de GUIs) que
    // vive físicamente en :core.

    // Integraciones blandas (softdepend en plugin.yml, chequeadas en runtime vía
    // Bukkit.getPluginManager().isPluginEnabled(...) antes de tocar sus clases):
    // llaves de bloque protegido (RPGRoll-Items) y efectos de estado al disparar
    // una trampa (RPGRoll-Effects). El addon debe arrancar sin ninguno de los dos.
    compileOnly(project(":items"))
    compileOnly(project(":effects"))

    // Torretas: reconocer mobs custom de RPGRoll-Mobs como objetivo hostil
    // (ver traps/integration/MobsIntegration.java) — softdepend igual criterio.
    compileOnly(project(":mobs"))

    // El mockito 5.15.2 de rpgroll.plugin-conventions no puede simular interfaces de Bukkit en el JDK 25
    // (ver dungeons/build.gradle.kts).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")

    // Visibilidad en tests para ContentParser/RPGContent (:common) — compileOnly
}
