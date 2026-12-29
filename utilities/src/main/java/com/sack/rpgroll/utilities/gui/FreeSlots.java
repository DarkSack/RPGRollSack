package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.Pockets;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.function.IntConsumer;

/**
 * Las primeras casillas de un menú, que un jugador usa como las de un cofre. Lo que manda es el inventario del dispositivo: cada clic se
 * resuelve aquí contra él, y si la casilla ya no es la que veía el jugador (otro la tocó, o una tubería), solo se le repinta.
 */
final class FreeSlots {
    private final Player player;
    private final Device device;
    private final Stacks stacks;
    private final PlayerSaves saves;
    private final IntConsumer redraw;
    /** Lo que ve en cada casilla. */
    private final ItemStack[] shown;
    /** El hueco del dispositivo que enseña la primera. */
    int first;

    FreeSlots(Player player, Device device, Stacks stacks, PlayerSaves saves, int count, IntConsumer redraw) {
        this.player = player;
        this.device = device;
        this.stacks = stacks;
        this.saves = saves;
        this.redraw = redraw;
        this.shown = new ItemStack[count];
    }

    /** Lo que hay ahora en esa casilla, que es lo que va a ver. */
    ItemStack draw(int i) {
        return shown[i] = first + i < device.inventory.size() ? device.inventory.get(first + i) : stacks.air();
    }

    /** Si esa casilla sigue como la ve; si no, se la repinta. */
    private boolean fresh(int i) {
        ItemStack now = device.inventory.get(first + i);
        ItemStack saw = shown[i];
        boolean same = stacks.empty(now) ? stacks.empty(saw)
                : !stacks.empty(saw) && now.getAmount() == saw.getAmount() && stacks.similar(now, saw);
        if (!same) {
            redraw.accept(i);
        }
        return same;
    }

    void moved(ItemStack what, int signed) {
        saves.moved(player, device, what, signed);
    }

    /** Como en un cofre; dice si algo cambió. */
    boolean click(InventoryClickEvent event, int i) {
        int slot = first + i;
        if (slot >= device.inventory.size() || !fresh(i)) {
            return false;
        }
        ItemStack here = device.inventory.get(slot);
        return switch (event.getClick()) {
            case LEFT, RIGHT -> cursor(slot, here, event.getCursor(), event.getClick() == ClickType.LEFT);
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                int n = stacks.empty(here) ? 0 : Math.min(here.getAmount(), Pockets.room(player, here, stacks));
                if (n == 0) {
                    yield false;
                }
                device.inventory.extract(slot, n, false);
                Pockets.give(player, here, n, stacks);
                moved(here, -n);
                yield true;
            }
            case NUMBER_KEY -> {
                ItemStack mine = player.getInventory().getItem(event.getHotbarButton());
                if (stacks.empty(here) && stacks.empty(mine)) {
                    yield false;
                }
                device.inventory.set(slot, mine);
                player.getInventory().setItem(event.getHotbarButton(), stacks.empty(here) ? null : here);
                swapped(here, mine);
                yield true;
            }
            default -> false;
        };
    }

    private void swapped(ItemStack out, ItemStack in) {
        if (!stacks.empty(out)) {
            moved(out, -out.getAmount());
        }
        if (!stacks.empty(in)) {
            moved(in, in.getAmount());
        }
    }

    private boolean cursor(int slot, ItemStack here, ItemStack cursor, boolean left) {
        if (stacks.empty(cursor)) {
            if (stacks.empty(here)) {
                return false;
            }
            ItemStack got = device.inventory.extract(slot, left ? here.getAmount() : (here.getAmount() + 1) / 2, false);
            player.setItemOnCursor(got);
            moved(got, -got.getAmount());
            return true;
        }
        int max = stacks.maxStack(cursor);
        boolean empty = stacks.empty(here);
        if (!empty && !stacks.similar(here, cursor)) {
            if (cursor.getAmount() > max) {
                return false;
            }
            device.inventory.set(slot, cursor);
            player.setItemOnCursor(here);
            swapped(here, cursor);
            return true;
        }
        int there = empty ? 0 : here.getAmount();
        int n = Math.min(left ? cursor.getAmount() : 1, max - there);
        if (n <= 0) {
            return false;
        }
        device.inventory.set(slot, stacks.withAmount(cursor, there + n));
        player.setItemOnCursor(n == cursor.getAmount() ? null : stacks.withAmount(cursor, cursor.getAmount() - n));
        moved(cursor, n);
        return true;
    }

    /**
     * El reparto ya lo calculó el juego, también lo que queda en el cursor: aquí se apunta lo que cae en el cofre y se deja pasar. Si
     * toca algo que no es un hueco o que cambió, sigue cancelado. Dice si pasó algo.
     */
    boolean drag(InventoryDragEvent event, int menuSize) {
        boolean ok = true;
        for (int raw : event.getNewItems().keySet()) {
            ok &= raw >= menuSize || raw < shown.length && first + raw < device.inventory.size() && fresh(raw);
        }
        if (!ok) {
            return false;
        }
        event.setCancelled(false);
        event.getNewItems().forEach((raw, now) -> {
            if (raw < shown.length) {
                int slot = first + raw;
                int before = device.inventory.get(slot).getAmount();
                device.inventory.set(slot, now);
                moved(now, now.getAmount() - before);
            }
        });
        return true;
    }

    /** Mayús en el inventario del jugador: a cualquier hueco. Dice si entró algo. */
    boolean shift(InventoryClickEvent event) {
        ItemStack stack = event.getCurrentItem();
        if (event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY || stacks.empty(stack)) {
            return false;
        }
        int in = device.inventory.insertInternal(stack, false);
        if (in > 0) {
            event.setCurrentItem(in == stack.getAmount() ? null : stacks.withAmount(stack, stack.getAmount() - in));
            moved(stack, in);
        }
        return in > 0;
    }
}
