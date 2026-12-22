plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.13"

base.archivesName.set("RPGRoll-Quests")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common).
    // Este addon usa RPGRollAPI (jugador, razas, clases, jobs, skills, economía Vault)
    // que vive físicamente en :core.

    // VaultAPI es compileOnly en :core (no se propaga transitivamente) — hace falta
    // repetirlo acá porque el tipo Economy se referencia directamente (a través de
    // RPGRollAPI.getEconomyProvider().getEconomy()) en varias clases de este addon.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    compileOnly("me.clip:placeholderapi:2.11.5")

    // compileOnly no se propaga al source set de test (:api/:common ya los aporta
    // rpgroll.addon-conventions; :core hace falta declararlo acá).

    // El mockito 5.15.2 de rpgroll.plugin-conventions no puede simular interfaces de Bukkit en el JDK 25
    // (ver dungeons/build.gradle.kts).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
}
