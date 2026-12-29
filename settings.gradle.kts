rootProject.name = "RPGRoll"

pluginManagement {
    includeBuild("build-logic")
}

include(
    "api",
    "common",
    "licensing",
    "core",
    "npcs",
    "crates",
    "enchantments",
    "quests",
    "items",
    "ascension",
    "mobs",
    "dungeons",
    "guilds",
    "chat",
    "fx",
    "effects",
    "magic",
    "seasons",
    "fishing",
    "sackresourcepack",
    "ranching",
    "workers",
    "economy",
    "crafting",
    "tab",
    "extras",
    "traps",
    "pass",
    "furniture",
    "recipes",
    "machines",
    "disasters",
    "emotes",
    "structures",
    "utilities",
    "utilities-machines",
    "utilities-transport",
    "utilities-storage",
    "machines-vehicles",
    "combat",
    "traders",
    "cooking",

    // Herramienta de escritorio para los compradores, no un plugin.
    "packinstaller"
)