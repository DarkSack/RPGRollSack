package com.sack.rpgroll.cooking.crop;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;

/**
 * Cada dibujo es un estado del hilo o de la alfombra de musgo pálido que no sale jugando, y el paquete de recursos lo pinta como
 * planta. No usa entidades.
 */
public final class StateSkin implements CropSkin {

    private final Map<String, BlockData> states = new HashMap<>();

    public StateSkin() {
        CropLook.states().forEach((look, state) -> states.put(look, Bukkit.createBlockData("minecraft:" + state)));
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
        return CropLook.CARRIERS.contains(block.getType()) && block.getBlockData().equals(data(look));
    }

    @Override
    public boolean carries(Block block) {
        return carrier(block);
    }

    /** Nadie más deja un bloque así: con Nexo y los demás, que sí usan el hilo desarmado, se elige el otro aspecto. */
    @Override
    public boolean onlyOurs(Block block) {
        return CropLook.CARRIERS.contains(block.getType()) && CropLook.ours(block.getBlockData());
    }

    /** La alfombra no tiene debajo la que pide, y con cualquier cambio al lado el juego la quita. El hilo solo se deforma. */
    @Override
    public boolean fragile(Block block) {
        return block.getType() == Material.PALE_MOSS_CARPET && CropLook.ours(block.getBlockData());
    }

    /** El de cualquiera de los dos aspectos, para poder cambiar de uno a otro sin perder lo plantado. */
    static boolean carrier(Block block) {
        Material type = block.getType();
        return type == Material.STRUCTURE_VOID || CropLook.CARRIERS.contains(type) && CropLook.ours(block.getBlockData());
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
