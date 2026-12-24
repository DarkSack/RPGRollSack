package com.sack.rpgroll.cooking.served;

import com.sack.rpgroll.cooking.item.CookingItems;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Un plato servido en el mundo: una Interaction, que se pulsa y guarda el ítem, y su dibujo de pasajero. Ella es la única verdad: un
 * dibujo suelto sobra, y uno que falta se repone.
 */
public class ServedDisplays {

    private static final NamespacedKey ITEM = new NamespacedKey(CookingItems.NAMESPACE, "served");
    private static final NamespacedKey DRAWING = new NamespacedKey(CookingItems.NAMESPACE, "served_display");
    private static final float WIDTH = 0.8f;
    private static final float HEIGHT = 0.45f;

    /**
     * Lo que se ve de un ítem.
     *
     * @param solid si es un modelo que se apoya en la mesa, o un icono plano que hay que tumbar
     */
    public record Look(ItemStack item, boolean solid) {

        /** La postura con la que se apoya a esa altura del punto donde está la entidad. */
        public Transformation pose(float y) {
            return solid ? new Transformation(new Vector3f(0, y + 0.5f, 0), new AxisAngle4f(), new Vector3f(1, 1, 1), new AxisAngle4f())
                    : new Transformation(new Vector3f(0, y + 0.02f, 0), new AxisAngle4f((float) Math.toRadians(-90), 1, 0, 0),
                            new Vector3f(0.6f, 0.6f, 0.6f), new AxisAngle4f());
        }
    }

    private final Function<ItemStack, Look> look;
    private final Function<ItemStack, byte[]> write;
    private final Function<byte[], ItemStack> read;

    public ServedDisplays(Function<ItemStack, Look> look, Function<ItemStack, byte[]> write, Function<byte[], ItemStack> read) {
        this.look = look;
        this.write = write;
        this.read = read;
    }

    /** Pone el plato a esa altura del bloque. Vacío si otro plugin no deja aparecer la entidad. */
    Optional<Interaction> spawn(Block support, double height, float yaw, ItemStack item) {
        Location at = new Location(support.getWorld(), support.getX() + 0.5, support.getY() + height, support.getZ() + 0.5, yaw, 0);
        Interaction dish = support.getWorld().spawn(at, Interaction.class, d -> {
            d.setPersistent(true);
            d.setInteractionWidth(WIDTH);
            d.setInteractionHeight(HEIGHT);
            d.setResponsive(true);
            d.getPersistentDataContainer().set(ITEM, PersistentDataType.BYTE_ARRAY, write.apply(item));
        });
        if (!dish.isValid()) {
            return Optional.empty();
        }
        draw(dish);
        return Optional.of(dish);
    }

    static boolean isDish(Entity entity) {
        return entity instanceof Interaction && entity.getPersistentDataContainer().has(ITEM, PersistentDataType.BYTE_ARRAY);
    }

    /** Vacío si no es un plato, si ya no está o si no se entiende lo que guarda. */
    Optional<ItemStack> item(Interaction dish) {
        byte[] bytes = dish.isValid() ? dish.getPersistentDataContainer().get(ITEM, PersistentDataType.BYTE_ARRAY) : null;
        if (bytes == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(read.apply(bytes));
        } catch (RuntimeException e) {
            return Optional.empty(); // de una versión que sí lo entiende: no se toca
        }
    }

    void change(Interaction dish, ItemStack item) {
        dish.getPersistentDataContainer().set(ITEM, PersistentDataType.BYTE_ARRAY, write.apply(item));
        draw(dish);
    }

    void remove(Interaction dish) {
        removeDrawing(dish);
        dish.remove();
    }

    void removeDrawing(Entity dish) {
        dish.getPassengers().stream().filter(ServedDisplays::isDrawing).forEach(Entity::remove);
    }

    /** El bloque en el que se apoya. */
    static Block support(Entity dish) {
        return dish.getLocation().subtract(0, 0.01, 0).getBlock();
    }

    static List<Interaction> on(Block support) {
        return support.getWorld().getNearbyEntities(BoundingBox.of(support).expand(0, 0.1, 0), e -> isDish(e) && support(e).equals(support))
                .stream().map(Interaction.class::cast).toList();
    }

    /** Con las entidades del chunk ya cargadas: borra los dibujos sueltos y repone o pone al día los demás. */
    void reconcile(Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (isDrawing(entity) && !(entity.getVehicle() instanceof Interaction vehicle && isDish(vehicle))) {
                entity.remove();
            } else if (isDish(entity)) {
                draw((Interaction) entity);
            }
        }
    }

    private void draw(Interaction dish) {
        ItemStack item = item(dish).orElse(null);
        if (item == null) {
            return;
        }
        Look seen = look.apply(item);
        ItemDisplay drawing = dish.getPassengers().stream().filter(ServedDisplays::isDrawing).map(ItemDisplay.class::cast).findFirst()
                .orElse(null);
        if (drawing == null) {
            drawing = dish.getWorld().spawn(dish.getLocation(), ItemDisplay.class, d -> {
                d.setPersistent(true);
                d.getPersistentDataContainer().set(DRAWING, PersistentDataType.BOOLEAN, true);
                dress(d, seen);
            });
            dish.addPassenger(drawing);
        } else {
            dress(drawing, seen);
        }
    }

    /** El pasajero va sentado en lo alto de la caja que se pulsa: el dibujo baja otra vez a la mesa. */
    private static void dress(ItemDisplay drawing, Look look) {
        drawing.setItemStack(look.item());
        drawing.setTransformation(look.pose(-HEIGHT));
    }

    private static boolean isDrawing(Entity entity) {
        return entity instanceof ItemDisplay && entity.getPersistentDataContainer().has(DRAWING, PersistentDataType.BOOLEAN);
    }
}
