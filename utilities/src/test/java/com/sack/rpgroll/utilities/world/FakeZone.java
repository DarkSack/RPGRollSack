package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lo que hay alrededor de una máquina de zona. */
class FakeZone extends FakeWorld implements ZoneWorld {
    final List<Loose> items = new ArrayList<>();
    final List<Orb> orbs = new ArrayList<>();
    final UUID swallowed = UUID.randomUUID();
    int looks;

    /** Un ítem suelto que cualquiera puede coger. */
    Loose drop(ItemStack s, int x) {
        Loose l = new Loose(UUID.randomUUID(), new BlockPos("w", x, 64, 0), s, 0, 500, null, null, true, false);
        items.add(l);
        return l;
    }

    Orb orb(long points, int x) {
        Orb o = new Orb(UUID.randomUUID(), new BlockPos("w", x, 64, 0), points, false);
        orbs.add(o);
        return o;
    }

    @Override public List<Loose> items(BlockPos center, int radius) {
        looks++;
        return List.copyOf(items);
    }

    @Override public List<Orb> orbs(BlockPos center, int radius) {
        looks++;
        return List.copyOf(orbs);
    }

    @Override public List<UUID> take(UUID entity) {
        if (!items.removeIf(l -> l.id().equals(entity)) && !orbs.removeIf(o -> o.id().equals(entity))) throw new AssertionError("no está");
        return List.of(swallowed, entity);
    }
}
