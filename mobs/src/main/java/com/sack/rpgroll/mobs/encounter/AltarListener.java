package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Locale;

/** Pulsar el bloque central de un altar con la ofrenda en la mano. */
public final class AltarListener implements Listener {

    private final EncounterService service;
    private final EncounterManager altars;
    private final Offerings offerings;
    private final LangManager lang;

    public AltarListener(EncounterService service, EncounterManager altars, Offerings offerings, LangManager lang) {
        this.service = service;
        this.altars = altars;
        this.offerings = offerings;
        this.lang = lang;
    }

    /** Al final, para respetar a quien haya negado el clic en ese terreno. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(PlayerInteractEvent event) {

        Block block = event.getClickedBlock();
        if (block == null || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY || !service.enabled()) {
            return;
        }
        EncounterDefinition altar = AltarShape.find(altars.getAll(), block, service.biome(block)).orElse(null);
        if (altar == null) {
            return;
        }

        Player player = event.getPlayer();
        if (!offerings.matches(altar, player.getInventory().getItemInMainHand())) {
            lang.send(player, "boss.needs", "boss", service.name(altar), "amount", altar.offeringAmount(), "item",
                    offerings.name(altar));
            // Si la ofrenda es un bloque, se quedaría puesto encima. Agachado se sigue pudiendo construir, y lo que
            // guarda cosas se abre como siempre.
            if (!player.isSneaking() && !(block.getState(false) instanceof Container)) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        service.start(player, altar, block).ifPresent(reason -> lang.send(player,
                "boss.closed." + reason.name().toLowerCase(Locale.ROOT), "boss", service.name(altar), "minutes",
                EncounterService.minutes(service.cooldowns().left(player, altar))));
    }

}
