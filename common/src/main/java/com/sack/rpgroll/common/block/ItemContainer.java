package com.sack.rpgroll.common.block;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.List;

/**
 * Un contenedor de objetos que no es un bloque del juego: un mueble con almacén, un cajón. Quien lo tiene guarda sus
 * objetos; aquí solo se miran, se meten y se sacan. Solo hilo principal, y mientras esté cargado.
 */
public interface ItemContainer {

    /** Su bloque; siempre el mismo, se pregunte por el que se pregunte de los que ocupa. */
    Block anchor();

    /** Todos los bloques que ocupa, {@link #anchor()} incluido. */
    List<Block> cells();

    int slots();

    /** Lo que hay en ese hueco, una unidad; vacío si nada. */
    ItemStack item(int slot);

    /** Cuánto hay en ese hueco; puede pasar de una pila. */
    long amount(int slot);

    /** Si puede meter y sacar. Las protecciones del terreno también las mira quien implementa esto. */
    boolean may(Player player);

    /** Cuánto entra; con {@code simulate}, cuánto entraría. */
    int insert(ItemStack stack, boolean simulate);

    /** Saca hasta {@code amount} de ese hueco; cuánto salió. */
    int take(int slot, int amount);

    /**
     * Datos que se guardan en el disco a la vez que lo de dentro, nunca antes ni después. Con ellos las tuberías de
     * RPGRoll-Utilities corrigen lo que una caída deje a medias. Null si no los hay: funciona igual, con el riesgo de sacar a mano.
     */
    default PersistentDataContainer data() {
        return null;
    }
}
