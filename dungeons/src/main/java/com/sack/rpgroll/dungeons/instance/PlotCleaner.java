package com.sack.rpgroll.dungeons.instance;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Limpia una parcela: quita todo lo que no es un jugador dentro de su caja. Nunca con un miembro de la corrida dentro.
 * Sin {@code keep-inventory}, los objetos que tiró un jugador vuelven a su inventario (o a sus pies si está lleno).
 */
public final class PlotCleaner {

    private final boolean keepInventory;
    private final Function<UUID, Player> players;

    public PlotCleaner(boolean keepInventory, Function<UUID, Player> players) {
        this.keepInventory = keepInventory;
        this.players = players;
    }

    /** @return false si no limpió porque hay un miembro dentro */
    public boolean clean(World world, BoundingBox area, Collection<UUID> members) {

        for (UUID memberId : members) {
            Player member = players.apply(memberId);
            if (member != null && world.equals(member.getWorld())
                    && area.contains(member.getLocation().toVector())) {
                return false;
            }
        }

        for (Entity entity : List.copyOf(world.getNearbyEntities(area))) {
            if (entity instanceof Player) {
                continue;
            }
            if (!keepInventory && entity instanceof Item item) {
                giveBack(item);
            }
            entity.remove();
        }
        return true;
    }

    private void giveBack(Item item) {

        UUID ownerId = item.getThrower();
        Player owner = ownerId == null ? null : players.apply(ownerId);
        if (owner == null) {
            return;
        }
        for (ItemStack leftover : owner.getInventory().addItem(item.getItemStack()).values()) {
            Location feet = owner.getLocation();
            owner.getWorld().dropItem(feet, leftover);
        }
    }
}
