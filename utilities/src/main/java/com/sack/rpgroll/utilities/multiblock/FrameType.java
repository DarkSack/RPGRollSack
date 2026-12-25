package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import org.bukkit.Material;

import java.util.function.Supplier;

/**
 * Una carcasa: la pieza con la que se montan las máquinas de varios bloques. Como un cable, no guarda nada y al romperla
 * sale un ítem que se apila.
 */
public final class FrameType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;

    public FrameType(BlockDef def, Supplier<BlockLook> look) {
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
