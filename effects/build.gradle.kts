plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.10"

base.archivesName.set("RPGRoll-Effects")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common).
    // :core es el framework de GUIs compartido (InventoryGUI/ItemBuilder).
    // :fx es la capa de renderizado (partículas/sonidos/títulos/bossbar) que
    // este motor de estados usa internamente para sus componentes visuales/sonoros.
    compileOnly(project(":fx"))
    // Solo para las condiciones GUILD/TEAM — softdepend real (isReady() se
    // chequea siempre antes de tocar GuildsAPI, ver EffectConditionEvaluator).
    compileOnly(project(":guilds"))
    // %rpgrolleffects_...% — softdepend: solo se registra si PlaceholderAPI está instalado.
    compileOnly("me.clip:placeholderapi:2.11.5")

    // El mockito 5.15.2 de rpgroll.plugin-conventions no puede simular interfaces de Bukkit en el JDK 25
    // (ver dungeons/build.gradle.kts).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
}
