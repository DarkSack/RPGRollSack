package com.sack.rpgroll.furniture.storage;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.common.block.ItemContainerEvent;
import com.sack.rpgroll.common.block.ItemContainerEvent.Change;
import com.sack.rpgroll.common.block.ItemContainers;
import com.sack.rpgroll.furniture.core.FurnitureDefinition;
import com.sack.rpgroll.furniture.placed.BlockKey;
import com.sack.rpgroll.furniture.placed.FurnitureService;
import com.sack.rpgroll.furniture.placed.PlacedFurniture;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Los muebles con almacén, para las tuberías y el indexador de Utilities y para quien los pida. Necesita la Lib 1.1.19. */
public final class FurnitureContainers implements ItemContainers, FurnitureService.Watch {

    private final FurnitureService service;
    private final StorageService storage;
    private final Consumer<ItemContainerEvent> events;

    FurnitureContainers(FurnitureService service, StorageService storage, Consumer<ItemContainerEvent> events) {
        this.service = service;
        this.storage = storage;
        this.events = events;
    }

    public static void publish(Plugin plugin, FurnitureService service, StorageService storage) {
        FurnitureContainers containers = new FurnitureContainers(service, storage, ItemContainerEvent::callEvent);
        service.watch(containers);
        ItemContainers.register(plugin, containers);
    }

    @Override
    public Optional<ItemContainer> at(Block cell) {
        return service.at(cell).flatMap(this::of);
    }

    private Optional<ItemContainer> of(PlacedFurniture furniture) {
        return service.definition(furniture).filter(d -> d.functions().storage() != null).map(d -> new Stored(furniture, d));
    }

    @Override
    public void appeared(PlacedFurniture furniture) {
        tell(furniture, Change.APPEARED);
    }

    @Override
    public void leaving(PlacedFurniture furniture, boolean gone) {
        tell(furniture, gone ? Change.REMOVED : Change.UNLOADED);
    }

    private void tell(PlacedFurniture furniture, Change change) {
        of(furniture).ifPresent(c -> events.accept(new ItemContainerEvent(c, change)));
    }

    private final class Stored implements ItemContainer {

        private final PlacedFurniture furniture;
        private final FurnitureDefinition def;

        Stored(PlacedFurniture furniture, FurnitureDefinition def) {
            this.furniture = furniture;
            this.def = def;
        }

        private Inventory live() {
            return storage.live(furniture, def);
        }

        @Override
        public Block anchor() {
            return furniture.anchor();
        }

        @Override
        public List<Block> cells() {
            return Stream.concat(Stream.of(anchor()), furniture.barriers().stream().map(BlockKey::block).filter(Objects::nonNull))
                    .distinct().toList();
        }

        @Override
        public int slots() {
            return live().getSize();
        }

        @Override
        public ItemStack item(int slot) {
            ItemStack there = live().getItem(slot);
            return empty(there) ? ItemStack.empty() : there.asOne();
        }

        @Override
        public long amount(int slot) {
            ItemStack there = live().getItem(slot);
            return empty(there) ? 0 : there.getAmount();
        }

        /** Las mismas reglas que abrirlo a mano y, además, las de retirarlo: una tubería no lleva a nadie delante. */
        @Override
        public boolean may(Player player) {
            return service.canRemove(player, furniture) == FurnitureService.RemoveResult.OK
                    && (!def.functions().storage().ownerOnly() || furniture.owner() == null || furniture.ownedBy(player.getUniqueId())
                    || player.hasPermission("rpgroll.furniture.bypass"));
        }

        @Override
        public int insert(ItemStack stack, boolean simulate) {
            Inventory inventory = live();
            int room = 0;
            for (ItemStack there : inventory.getContents()) {
                if (empty(there)) {
                    room += stack.getMaxStackSize();
                } else if (there.isSimilar(stack)) {
                    room += Math.max(0, there.getMaxStackSize() - there.getAmount());
                }
            }
            int in = Math.min(room, stack.getAmount());
            if (!simulate && in > 0) {
                inventory.addItem(stack.asQuantity(in));
                storage.changed(furniture);
            }
            return in;
        }

        @Override
        public int take(int slot, int amount) {
            Inventory inventory = live();
            ItemStack there = inventory.getItem(slot);
            if (empty(there) || amount <= 0) {
                return 0;
            }
            int out = Math.min(amount, there.getAmount());
            inventory.setItem(slot, out == there.getAmount() ? null : there.asQuantity(there.getAmount() - out));
            storage.changed(furniture);
            return out;
        }

        @Override
        public PersistentDataContainer data() {
            return furniture.display().getPersistentDataContainer();
        }

        private static boolean empty(ItemStack s) {
            return s == null || s.isEmpty();
        }
    }
}
