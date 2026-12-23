package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.integration.ItemsIntegration;

import net.kyori.adventure.text.Component;

import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/** La ofrenda de un altar: un ítem vanilla sin tocar, o uno de RPGRoll-Items por su id. */
public class Offerings {

    /** ¿Basta con lo que lleva en la mano? */
    public boolean matches(EncounterDefinition altar, ItemStack hand) {

        if (hand == null || hand.isEmpty() || hand.getAmount() < altar.offeringAmount()) {
            return false;
        }
        Optional<String> id = ItemsIntegration.idOf(hand);
        if (id.isPresent()) {
            return id.get().equalsIgnoreCase(altar.offeringItem());
        }
        ItemStack wanted = ItemsIntegration.resolveItemStack(altar.offeringItem());
        return wanted != null && wanted.isSimilar(hand);
    }

    /** Su nombre, en el idioma del cliente si es vanilla. */
    public Component name(EncounterDefinition altar) {
        ItemStack item = ItemsIntegration.resolveItemStack(altar.offeringItem());
        return item == null ? Component.text(altar.offeringItem()) : item.effectiveName();
    }

    /** El montón entero, o {@code null} si ese ítem no existe. */
    public ItemStack of(EncounterDefinition altar) {
        ItemStack item = ItemsIntegration.resolveItemStack(altar.offeringItem());
        return item == null ? null : item.asQuantity(altar.offeringAmount());
    }

}
