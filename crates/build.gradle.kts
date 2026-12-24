plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.1.13"

base.archivesName.set("RPGRoll-Crates")

dependencies {
    // rpgroll.addon-conventions ya agrega compileOnly(:api) y compileOnly(:common),
    // pero este addon también usa InventoryGUI/ItemBuilder (framework de GUIs) que
    // vive físicamente en :core.

    // DecentHolograms: tiene que ser la misma instancia que corre en el servidor
    // (el holograma real, no una copia embebida) — por eso compileOnly, nunca se
    // empaqueta. El repositorio de JitPack ya está declarado en rpgroll.plugin-conventions.
    compileOnly("com.github.decentsoftware-eu.DecentHolograms:decentholograms:2.10.1")

    // Los lucky blocks pueden dar dinero (acción MONEY), por Vault.
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // Los tesoros meten en su botín ítems de RPGRoll-Items (softdepend; solo si está activo).
    compileOnly(project(":items"))

    // La de rpgroll.plugin-conventions no puede instrumentar las interfaces de Bukkit en el JDK 25 (ver :chat).
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.23.0")

    // Visibilidad en tests para ContentParser/RPGContent (:common) — compileOnly
}
