plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.0.3"

base.archivesName.set("RPGRoll-Traders")

dependencies {
    // Monedas de RPGRoll-Economy (softdepend); solo las toca currency/EconomyCurrency.
    compileOnly(project(":economy"))
    testImplementation(project(":economy"))
    // Moneda única por Vault si no hay Economy; solo la toca currency/VaultCurrency.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // Cuerpos con el aspecto de un mob (softdepend); solo los toca body/MobsBody.
    compileOnly(project(":mobs"))
    testImplementation(project(":mobs"))

    // Facciones y misiones (softdepend); solo las tocan reputation/AscensionLink, contract/QuestContracts,
    // listener/ContractQuestListener y listener/QuestReputationListener.
    compileOnly(project(":ascension"))
    testImplementation(project(":ascension"))
    compileOnly(project(":quests"))
    testImplementation(project(":quests"))

    // Estaciones de fabricar y cocinar (softdepend); solo las toca listener/CraftingGoalListener.
    compileOnly(project(":crafting"))
    testImplementation(project(":crafting"))

    // Comerciantes y contratos de mazmorra (softdepend); solo la toca integration/DungeonLink.
    compileOnly(project(":dungeons"))
    testImplementation(project(":dungeons"))

    // Comerciantes en lo que construyen los jugadores (softdepend); solo la toca integration/StructuresLink.
    compileOnly(project(":structures"))
    testImplementation(project(":structures"))

    // Platos y cultivos en los contratos (softdepend); solo la tocan item/CookingBridge y listener/CookingGoalListener.
    compileOnly(project(":cooking"))
    testImplementation(project(":cooking"))

    // La estación (softdepend); solo la toca integration/SeasonsLink.
    compileOnly(project(":seasons"))
    testImplementation(project(":seasons"))

    // Datos para otros plugins (softdepend); solo lo toca integration/TradersPlaceholders.
    compileOnly("me.clip:placeholderapi:2.11.5")
    testImplementation("me.clip:placeholderapi:2.11.5")

    // Ítems de otros plugins (softdepend); solo los tocan item/ItemsAdderBridge, item/OraxenBridge e item/NexoBridge.
    listOf("com.github.LoneDev6:API-ItemsAdder:3.6.3-beta-14", "io.th0rgal:oraxen:1.222.1", "com.nexomc:nexo:1.31.0").forEach {
        compileOnly(it) { isTransitive = false }
        testImplementation(it) { isTransitive = false }
    }

    // Simular MobEngine y ModelsIntegration en las pruebas carga sus firmas, que usan Vault y FreeMinecraftModels.
    testImplementation("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    testRuntimeOnly("com.magmaguy:FreeMinecraftModels:2.12.3") {
        isTransitive = false
    }

    // SQLite y MariaDB solo en pruebas: en el servidor SQLite viene con Paper y MariaDB llega por `libraries:`.
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:3.5.11")
}

repositories {
    maven("https://repo.magmaguy.com/releases")
    maven("https://repo.oraxen.com/releases") { content { includeGroup("io.th0rgal") } }
    maven("https://repo.nexomc.com/releases") { content { includeGroup("com.nexomc") } }
}
