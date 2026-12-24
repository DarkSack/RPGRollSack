plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.14"

base.archivesName.set("RPGRoll-Furniture")

dependencies {
    // El carpintero cobra en dinero además de materiales, por Vault.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // El pack de Java que trae el jar (resourcepack/) se registra en
    // SackResourcePack si está instalado. softdepend: sin él, el dueño del
    // servidor sirve el pack por su cuenta.
    compileOnly(project(":sackresourcepack"))

    // La de rpgroll.plugin-conventions no puede instrumentar las interfaces de Bukkit en el JDK 25 (ver :chat).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")
}
