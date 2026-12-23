package com.sack.rpgroll.cooking.crop;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;

/** Cada dibujo es un estado del hilo, que el paquete de recursos pinta como planta. No usa entidades. */
public final class WireSkin implements CropSkin {

    private final Map<String, BlockData> states = new HashMap<>();

    public WireSkin() {
        CropLook.states().forEach((look, state) -> states.put(look, Bukkit.createBlockData("minecraft:tripwire[" + state + "]")));
    }

    private BlockData data(String look) {
        return states.getOrDefault(look, states.get(CropLook.known(look)));
    }

    @Override
    public void show(Block block, String look) {
        block.setBlockData(data(look), false);
    }

    @Override
    public boolean shows(Block block, String look) {
        return block.getType() == Material.TRIPWIRE && block.getBlockData().equals(data(look));
    }

    @Override
    public boolean carries(Block block) {
        return carrier(block);
    }

    /** Nadie más deja un hilo desarmado: con Nexo y los demás, que sí los usan, se elige el otro aspecto. */
    @Override
    public boolean onlyOurs(Block block) {
        return block.getType() == Material.TRIPWIRE && CropLook.ours(block.getBlockData());
    }

    /** El de cualquiera de los dos aspectos, para poder cambiar de uno a otro sin perder lo plantado. */
    static boolean carrier(Block block) {
        Material type = block.getType();
        return type == Material.STRUCTURE_VOID || type == Material.TRIPWIRE && CropLook.ours(block.getBlockData());
    }

    @Override
    public void clear(Block block) {
        block.setType(Material.AIR);
    }

    @Override
    public void forget(Block block) {
        // no hay nada aparte del bloque
    }
}
