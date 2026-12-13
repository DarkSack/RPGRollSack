plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.1.0"

base.archivesName.set("RPGRoll-Traders")

dependencies {
    // Monedas de RPGRoll-Economy (softdepend); solo las toca currency/EconomyCurrency.
    compileOnly(project(":economy"))
    testImplementation(project(":economy"))
    // Moneda única por Vault si no hay Economy; solo la toca currency/VaultCurrency.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // SQLite y MariaDB solo en pruebas: en el servidor SQLite viene con Paper y MariaDB llega por `libraries:`.
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:3.5.11")
}
