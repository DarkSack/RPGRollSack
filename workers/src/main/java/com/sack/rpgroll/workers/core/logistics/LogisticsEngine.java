package com.sack.rpgroll.workers.core.logistics;

import com.sack.rpgroll.workers.core.worker.Worker;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Vacía el inventario cargado de un worker en el {@code Container} vanilla real que hay debajo del almacén. */
public class LogisticsEngine {

    /** Si hay salario por entrega, los objetos se quedan en el almacén solo si se cobra con éxito. */
    public void deposit(Worker worker, Warehouse warehouse, BooleanSupplier charge) {

        if (worker.carriedTotal() == 0) {
            return;
        }

        Block block = warehouse.location().getBlock();

        if (!(block.getState() instanceof Container container)) {
            return;
        }

        var inventory = container.getInventory();
        ItemStack[] before = charge == null ? null : Arrays.stream(inventory.getStorageContents())
                .map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
        Map<String, Integer> remaining = new HashMap<>();

        for (var entry : worker.carriedItems().entrySet()) {

            String materialName = entry.getKey();
            if (!warehouse.accepts(materialName)) {
                continue;
            }

            Material material = parseMaterial(materialName);

            if (material == null) {
                continue;
            }

            int amount = entry.getValue();

            if (amount <= 0) {
                continue;
            }

            Map<Integer, ItemStack> leftover = inventory.addItem(new ItemStack(material, amount));
            int leftoverAmount = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
            if (leftoverAmount < amount) {
                remaining.put(materialName, leftoverAmount);
            }
        }

        List<ItemStack> kept = new ArrayList<>();
        boolean moved = !remaining.isEmpty();

        for (ItemStack stack : worker.carriedStacks()) {

            int left = accepts(warehouse, stack)
                    ? inventory.addItem(stack.clone()).values().stream().mapToInt(ItemStack::getAmount).sum() : stack.getAmount();

            moved |= left < stack.getAmount();

            if (left > 0) {
                ItemStack rest = stack.clone();
                rest.setAmount(left);
                kept.add(rest);
            }
        }

        if (!moved) {
            return;
        }

        if (charge != null) {
            boolean paid = false;
            try {
                paid = charge.getAsBoolean();
            } finally {
                if (!paid) {
                    inventory.setStorageContents(before);
                }
            }
            if (!paid) {
                return;
            }
        }

        remaining.forEach((materialName, leftoverAmount) -> {
            if (leftoverAmount == 0) {
                worker.carriedItems().remove(materialName);
            } else {
                worker.carriedItems().put(materialName, leftoverAmount);
            }
        });
        worker.carriedStacks().clear();
        worker.carriedStacks().addAll(kept);
    }

    /** El filtro vale por el material o por el modelo, que en los ítems de otros módulos lleva su id: {@code rpgroll_cooking:tomato}. */
    private static boolean accepts(Warehouse warehouse, ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        return warehouse.accepts(stack.getType().name())
                || meta != null && meta.hasItemModel() && warehouse.accepts(meta.getItemModel().toString());
    }

    private Material parseMaterial(String raw) {
        try {
            return Material.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

}
