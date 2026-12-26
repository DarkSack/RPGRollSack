package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import org.bukkit.Material;

import java.util.function.Supplier;

/** Tubería (tipo {@code pipe} de blocks/): como un cable, une y no guarda nada. */
public final class PipeType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;

    public PipeType(BlockDef def, Supplier<BlockLook> look) {
        this.def = def;
        this.look = look;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
