package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** TradeInventory sobre {@code getStorageContents()} del jugador. Solo en el hilo principal. */
public final class PlayerTradeInventory implements TradeInventory {

    private final Player player;
    private final ItemMatcher matcher;

    public PlayerTradeInventory(Player player, ItemMatcher matcher) {
        this.player = player;
        this.matcher = matcher;
    }

    private PlayerInventory inventory() {
        return player.getInventory();
    }

    @Override
    public int count(ItemRef ref) {
        Predicate<ItemStack> p = matcher.predicate(ref);
        int n = 0;
        for (ItemStack s : inventory().getStorageContents()) {
            if (p.test(s)) {
                n += s.getAmount();
            }
        }
        return n;
    }

    @Override
    public boolean canFit(List<ItemStack> toAdd, List<ItemStackDef> freedBy) {
        ItemStack[] contents = inventory().getStorageContents();
        ItemStack[] proto = new ItemStack[contents.length];
        int[] amount = new int[contents.length];
        for (int i = 0; i < contents.length; i++) {
            if (!ItemMatcher.isEmpty(contents[i])) {
                proto[i] = contents[i];
                amount[i] = contents[i].getAmount();
            }
        }
        for (ItemStackDef def : freedBy) {
            Predicate<ItemStack> p = matcher.predicate(def.ref());
            int left = def.amount();
            for (int i = 0; i < proto.length && left > 0; i++) {
                if (proto[i] != null && amount[i] > 0 && p.test(proto[i])) {
                    int n = Math.min(left, amount[i]);
                    amount[i] -= n;
                    left -= n;
                }
            }
        }
        for (ItemStack add : toAdd) {
            int left = add.getAmount();
            int max = Math.max(1, add.getMaxStackSize());
            for (int i = 0; i < proto.length && left > 0; i++) {
                if (proto[i] != null && amount[i] > 0 && amount[i] < max && proto[i].isSimilar(add)) {
                    int n = Math.min(left, max - amount[i]);
                    amount[i] += n;
                    left -= n;
                }
            }
            for (int i = 0; i < proto.length && left > 0; i++) {
                if (amount[i] == 0) {
                    int n = Math.min(left, max);
                    proto[i] = add;
                    amount[i] = n;
                    left -= n;
                }
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<ItemStack> take(ItemRef ref, int amount) {
        Predicate<ItemStack> p = matcher.predicate(ref);
        ItemStack[] contents = inventory().getStorageContents();
        List<ItemStack> taken = new ArrayList<>();
        int left = amount;
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack s = contents[i];
            if (!p.test(s)) {
                continue;
            }
            int n = Math.min(left, s.getAmount());
            ItemStack copy = s.clone();
            copy.setAmount(n);
            taken.add(copy);
            if (n == s.getAmount()) {
                contents[i] = null;
            } else {
                s.setAmount(s.getAmount() - n);
            }
            left -= n;
        }
        inventory().setStorageContents(contents);
        return taken;
    }

    @Override
    public List<ItemStack> give(List<ItemStack> stacks) {
        if (stacks.isEmpty()) {
            return List.of();
        }
        // Darle algo a quien ya salió, o a quien murió y aún no reaparece, es perderlo.
        if (!player.isConnected() || player.isDead()) {
            throw new IllegalStateException(player.getName() + " no puede recibir ítems ahora");
        }
        return new ArrayList<>(inventory().addItem(stacks.toArray(ItemStack[]::new)).values());
    }
}
