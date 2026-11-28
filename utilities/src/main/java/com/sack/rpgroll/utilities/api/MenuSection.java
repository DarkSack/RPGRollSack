package com.sack.rpgroll.utilities.api;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/** Una sección que una expansión añade al menú de Utilities. */
public record MenuSection(String id, int order, ItemStack icon, String permission, Consumer<Player> open) {}
