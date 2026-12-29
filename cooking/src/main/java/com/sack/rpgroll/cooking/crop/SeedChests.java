package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.station.Kitchen;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.LootGenerateEvent;

import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/** Las semillas que no da ninguna hierba salen en los cofres, al generarse su botín. */
public final class SeedChests implements Listener {

    private static final String FOLDER = "chests/";

    private final Supplier<Kitchen> kitchen;
    private final RandomGenerator random;

    public SeedChests(Supplier<Kitchen> kitchen, RandomGenerator random) {
        this.kitchen = kitchen;
        this.random = random;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLoot(LootGenerateEvent e) {
        NamespacedKey table = e.getLootTable().getKey();
        if (e.isPlugin() || !table.getNamespace().equals(NamespacedKey.MINECRAFT) || !table.getKey().startsWith(FOLDER)) {
            return;
        }
        String chest = table.getKey().substring(FOLDER.length());
        for (Crop crop : kitchen.get().content().crops()) {
            if (crop.source().chests().contains(chest) && random.nextDouble() < crop.source().chestChance()) {
                kitchen.get().items().create(crop.seed(), 1).ifPresent(e.getLoot()::add);
            }
        }
    }
}
