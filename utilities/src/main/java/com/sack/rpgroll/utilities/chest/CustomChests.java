package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.common.block.ItemContainers;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.logging.Level;

/**
 * Los contenedores de otros plugins ({@link ItemContainers}, Lib 1.1.19): solo se crea si la Lib los tiene. Los objetos son
 * de los jugadores y el código es de otros: un fallo suyo no mueve nada, y una cantidad imposible se recorta.
 */
final class CustomChests {
    private final Function<Block, Optional<ItemContainer>> find;
    private final BiConsumer<String, Throwable> log;
    /** Las clases que ya fallaron: se les pregunta cada segundo y llenarían el log. */
    private final Set<Class<?>> logged = new HashSet<>();

    CustomChests() {
        this(ItemContainers::find, (message, failure) -> Bukkit.getLogger().log(Level.WARNING, message, failure));
    }

    CustomChests(Function<Block, Optional<ItemContainer>> find, BiConsumer<String, Throwable> log) {
        this.find = find;
        this.log = log;
    }

    boolean is(Block b) {
        return find.apply(b).isPresent();
    }

    private <T> T ask(Block b, T otherwise, Function<ItemContainer, T> question) {
        ItemContainer c = find.apply(b).orElse(null);
        if (c == null) return otherwise;
        try {
            return question.apply(c);
        } catch (RuntimeException | LinkageError failure) {
            if (logged.add(c.getClass())) {
                log.accept("El contenedor " + c.getClass().getName() + " falla y las tuberías lo saltan; no se repite este aviso.", failure);
            }
            return otherwise;
        }
    }

    Block anchor(Block b) {
        return ask(b, b, ItemContainer::anchor);
    }

    List<Block> cells(Block b) {
        return ask(b, List.of(b), ItemContainer::cells);
    }

    boolean may(Block b, Player p) {
        return ask(b, false, c -> c.may(p));
    }

    /** Una pila por hueco con todo lo que tiene, aunque pase del máximo; null si está vacío. */
    ItemStack[] contents(Block b) {
        return ask(b, new ItemStack[0], c -> {
            ItemStack[] out = new ItemStack[c.slots()];
            for (int i = 0; i < out.length; i++) {
                long n = c.amount(i);
                if (n > 0) out[i] = c.item(i).asQuantity((int) Math.min(n, Integer.MAX_VALUE));
            }
            return out;
        });
    }

    int insert(Block b, ItemStack s, boolean simulate) {
        return Math.clamp(ask(b, 0, c -> c.insert(s, simulate)), 0, s.getAmount());
    }

    int take(Block b, int slot, int amount) {
        return Math.clamp(ask(b, 0, c -> c.take(slot, amount)), 0, amount);
    }

    PersistentDataContainer data(Block b) {
        return ask(b, null, ItemContainer::data);
    }
}
