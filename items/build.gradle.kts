plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.18"

base.archivesName.set("RPGRoll-Items")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common).
    // :core para RPGRollAPI (jugador, jobs, skills, traits, economía) y el
    // framework de GUIs (InventoryGUI/ItemBuilder) que reutiliza el editor.

    // Integración nativa con RPGRoll-Enchantments (aplicar encantamientos
    // custom al crear un ítem) — softdepend en plugin.yml, se chequea en
    // runtime si el plugin está presente antes de usar estas clases.
    compileOnly(project(":enchantments"))

    // VaultAPI es compileOnly en :core (no se propaga transitivamente) — hace
    // falta repetirlo acá porque el componente "Economy" referencia el tipo
    // Economy directamente.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    compileOnly("me.clip:placeholderapi:2.11.5")

    // SackResourcePack es standalone (no depende de RPGRoll) pero expone su
    // AssetsAPI pública para que otros plugins registren texturas — acá se
    // usa para sincronizar packs/<nombre>/resourcepack/ automáticamente.
    // softdepend en plugin.yml, se chequea AssetsAPI.isReady() en runtime.
    compileOnly(project(":sackresourcepack"))

    // rpgroll.addon-conventions declara :api y :common como compileOnly, lo
    // que no se propaga al classpath de test — hace falta repetirlos acá
    // para que los tests unitarios puedan referenciar sus tipos (ej.

    // El mockito 5.15.2 de rpgroll.plugin-conventions no puede simular interfaces de Bukkit en el JDK 25
    // (ver dungeons/build.gradle.kts).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
}

// ContentPacksParseTest lee los ítems de packs/: sin esto, cambiar un pack no vuelve a pasar el test.
tasks.test {
    inputs.files(fileTree(rootProject.file("packs")) { include("*/RPGRoll-Items/**/*.yml") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
