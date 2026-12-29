plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.2.1"

base.archivesName.set("RPGRoll-Utilities")

dependencies {
    // El pack se registra en SackResourcePack si está instalado (softdepend).
    compileOnly(project(":sackresourcepack"))

    // Cobro por Vault (VaultEconomy vive en la Lib); sin Vault se omite el cobro.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // En el servidor vienen de Paper/Folia y de `libraries:`; en las pruebas, de aquí.
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:3.5.11")
}

// Con los 512 MB de Gradle ya no caben los dobles de todas las pruebas
tasks.test { maxHeapSize = "1g" }
