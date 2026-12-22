package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.traders.model.ItemRef;

import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Los ítems de otro plugin (ItemsAdder, Oraxen, Nexo), por su id en minúsculas. Un fallo suyo, porque aún está cargando o
 * es otra versión, cuenta como que no tiene el ítem: el intercambio sale como no disponible y no cobra nada.
 */
public final class ExternalItems implements Things.Give {

    /** Los de este servidor. Se ponen al arrancar, y por eso {@link ItemMatcher#ref} puede seguir siendo estático. */
    private static volatile List<ExternalItems> installed = List.of();

    private final String type;
    private final Supplier<Collection<String>> names;
    private final Function<String, ItemStack> make;
    private final Function<ItemStack, String> id;

    /**
     * @param make por el nombre tal cual lo escribe su plugin; null = no lo tiene
     * @param id   null = no es suyo
     */
    ExternalItems(String type, Supplier<Collection<String>> names, Function<String, ItemStack> make,
                  Function<ItemStack, String> id) {
        this.type = type;
        this.names = names;
        this.make = make;
        this.id = id;
    }

    public static void install(List<ExternalItems> items) {
        installed = List.copyOf(items);
    }

    static Optional<ExternalItems> of(String type) {
        return installed.stream().filter(e -> e.type.equals(type)).findFirst();
    }

    static Optional<ItemRef> ref(ItemStack stack) {
        return installed.stream().flatMap(e -> e.idOf(stack).map(i -> new ItemRef(e.type, i)).stream()).findFirst();
    }

    @Override
    public String type() {
        return type;
    }

    @Override
    public Collection<String> ids() {
        return ask(names).stream().flatMap(Collection::stream).map(ExternalItems::lower).toList();
    }

    /** Una copia: el ítem que devuelve su plugin puede ser el que guarda él. */
    @Override
    public Optional<ItemStack> create(String wanted) {
        return ask(names).stream().flatMap(Collection::stream).filter(wanted::equalsIgnoreCase).findFirst()
                .flatMap(name -> ask(() -> make.apply(name))).map(ItemStack::clone);
    }

    Optional<String> idOf(ItemStack stack) {
        return ask(() -> id.apply(stack)).map(ExternalItems::lower);
    }

    private static String lower(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    private static <T> Optional<T> ask(Supplier<T> question) {
        try {
            return Optional.ofNullable(question.get());
        } catch (RuntimeException | LinkageError e) {
            return Optional.empty();
        }
    }
}
