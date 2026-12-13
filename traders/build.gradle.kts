plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.1.0"

base.archivesName.set("RPGRoll-Traders")

dependencies {
    // SQLite y MariaDB solo en pruebas: en el servidor SQLite viene con Paper y MariaDB llega por `libraries:`.
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:3.5.11")
}
