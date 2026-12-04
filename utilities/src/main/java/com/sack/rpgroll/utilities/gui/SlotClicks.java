package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.ItemHandler;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Los clics sobre las ranuras de un dispositivo, iguales en todos sus menús. El evento ya viene cancelado y todo pasa por
 * {@link ItemHandler}; quien llama valida antes el menú y repinta después.
 */
final class SlotClicks {
    private SlotClicks() {
    }

    /** Solo clic simple y shift; número, doble clic, soltar y mano secundaria se ignoran (ya cancelados). */
    static void device(InventoryClickEvent event, Player player, Device device, int slot) {
        ItemHandler h = device.inventory;
        switch (event.getClick()) {
            case LEFT, RIGHT -> {
                ItemStack cursor = event.getCursor();
                if (cursor != null && !cursor.isEmpty()) {
                    int amount = event.getClick().isLeftClick() ? cursor.getAmount() : 1;
                    int in = h.insert(cursor.asQuantity(amount), false);
                    if (in > 0) {
                        int rest = cursor.getAmount() - in;
                        player.setItemOnCursor(rest <= 0 ? null : cursor.asQuantity(rest));
                        device.markDirty();
                    }
                } else {
                    ItemStack there = h.get(slot);
                    if (there.isEmpty()) {
                        return;
                    }
                    int amount = event.getClick().isLeftClick() ? there.getAmount() : (there.getAmount() + 1) / 2;
                    ItemStack got = h.extract(slot, amount, false);
                    if (!got.isEmpty()) {
                        player.setItemOnCursor(got);
                        device.markDirty();
                    }
                }
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                ItemStack there = h.get(slot);
                if (there.isEmpty()) {
                    return;
                }
                // Se mira cuánto cabe en el jugador y solo eso se retira: lo que no cabe se queda en el dispositivo.
                ItemStack sim = h.extract(slot, there.getAmount(), true);
                int want = sim.getAmount(); // addItem muta el argumento (rellenar pilas parciales): se lee antes
                int left = player.getInventory().addItem(sim).values().stream().mapToInt(ItemStack::getAmount).sum();
                int moved = want - left;
                if (moved > 0) {
                    h.extract(slot, moved, false);
                    device.markDirty();
                }
            }
            default -> { }
        }
    }

    /**
     * Un clic sencillo en el inventario del jugador es el del juego: sin él nada llegaría al cursor. Los demás siguen
     * cancelados (el doble clic recogería también del menú). Dice si lo era.
     */
    static boolean own(InventoryClickEvent event) {
        boolean simple = event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT;
        if (simple) {
            event.setCancelled(false);
        }
        return simple;
    }

    /** Shift+clic en el inventario del jugador: lo que cabe entra por {@link ItemHandler#insert}. Dice si entró algo. */
    static boolean player(InventoryClickEvent event, Device device) {
        ItemStack stack = event.getCurrentItem();
        if (event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY || stack == null || stack.isEmpty()) {
            return false;
        }
        int in = device.inventory.insert(stack, false);
        if (in <= 0) {
            return false;
        }
        int rest = stack.getAmount() - in;
        event.setCurrentItem(rest <= 0 ? null : stack.asQuantity(rest));
        device.markDirty();
        return true;
    }
}
