package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.inventory.ItemStack;

import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Lo que une un cofre del juego, el de su frente, con una red de tuberías: el extractor saca de él, el insertador mete en
 * él y el nodo hace las dos cosas.
 */
public final class EndType implements DeviceType {
    /** Dónde va la tarjeta del filtro avanzado. */
    public static final int CARD = 0;

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final BiConsumer<Device, EndType> work;
    private final Predicate<ItemStack> card;

    /** @param card si ese ítem es la tarjeta del filtro avanzado */
    public EndType(BlockDef def, Supplier<BlockLook> look, BiConsumer<Device, EndType> work, Predicate<ItemStack> card) {
        this.def = def;
        this.look = look;
        this.work = work;
        this.card = card;
    }

    /** Si saca de su cofre. */
    public boolean takes() { return !def.type().equals("inserter"); }

    /** Si mete en su cofre lo que llega por la red. */
    public boolean puts() { return !def.type().equals("extractor"); }

    /** Cuántos objetos saca por pasada. */
    public int rate() { return def.numbers().getOrDefault("rate", 0L).intValue(); }

    /** Si lleva puesta la tarjeta. */
    public boolean advanced(DeviceView d) { return card.test(d.items().get(CARD)); }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public LimitGroup limitGroup() { return LimitGroup.TRANSPORT; }
    @Override public int inventorySize() { return 9; }
    @Override public int tickInterval() { return 10; }
    @Override public boolean essential() { return false; }
    @Override public boolean accepts(int slot, ItemStack item) { return slot == CARD && card.test(item); }

    @Override public void tick(DeviceView d, long elapsed) {
        work.accept((Device) d, this); // la base crea todos los dispositivos
    }
}
