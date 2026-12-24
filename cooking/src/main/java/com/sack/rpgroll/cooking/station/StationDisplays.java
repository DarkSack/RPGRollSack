package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Look;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * El modelo de cada estación: un ItemDisplay marcado, en el centro de su bloque. Mientras cocina, las que tienen una pieza que se
 * mueve llevan otro para ella, que no se guarda en el mundo.
 */
public class StationDisplays {

    private static final NamespacedKey MARK = new NamespacedKey(CookingItems.NAMESPACE, "station_display");
    /** Un pelo más grande que el bloque, para que la rejilla no asome. */
    private static final float SCALE = 1.002f;
    private static final float RESULT_SCALE = 0.6f;

    private final BiFunction<String, Boolean, ItemStack> look;
    private final Function<String, ItemStack> partLook;
    private final Function<ItemStack, Look> resultLook;
    private final Map<Station, ItemDisplay> parts = new HashMap<>();
    private final Map<Station, Shown> results = new HashMap<>();

    /** Lo que hay encima de una estación, y de qué ítem es. */
    private record Shown(ItemDisplay display, ItemStack item) {
    }

    /**
     * @param look     el ítem que se ve, por estación y si está encendida
     * @param partLook el de la pieza que se mueve, o null si no se dibuja
     * @param resultLook el de algo que ya está hecho
     */
    public StationDisplays(BiFunction<String, Boolean, ItemStack> look, Function<String, ItemStack> partLook,
            Function<ItemStack, Look> resultLook) {
        this.look = look;
        this.partLook = partLook;
        this.resultLook = resultLook;
    }

    /** Crea el modelo si falta y lo pone según esté encendida o no. */
    public void show(Station station) {
        showPart(station);
        ItemStack item = look.apply(station.state().kind().id(), station.lit());
        List<ItemDisplay> found = find(station.block(), List.of(station.block().getChunk().getEntities()));
        if (!found.isEmpty()) {
            found.forEach(d -> d.setItemStack(item));
            return;
        }
        station.block().getWorld().spawn(center(station), ItemDisplay.class, d -> {
            d.setPersistent(true);
            d.setItemStack(item);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(SCALE, SCALE, SCALE),
                    new AxisAngle4f()));
            d.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
        });
    }

    private static Location center(Station station) {
        Block b = station.block();
        return new Location(b.getWorld(), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, station.facing() * 90f, 0);
    }

    private void showPart(Station station) {
        ItemDisplay part = parts.get(station);
        StationKind kind = station.state().kind();
        if (!station.lit() || !StationMotion.moves(kind)) {
            hidePart(station);
            return;
        }
        ItemStack item = part != null && part.isValid() ? null : partLook.apply(kind.id());
        if (item == null) {
            return;
        }
        parts.put(station, station.block().getWorld().spawn(center(station), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(item);
            d.setInterpolationDuration(StationService.PERIOD);
            d.setTransformation(StationMotion.pose(kind, 0, SCALE));
        }));
    }

    /** Pone encima lo primero que hay por recoger, para que se vea de lejos que ya está. */
    public void showResult(Station station) {
        ItemStack ready = station.state().outputs().stream().filter(Objects::nonNull).findFirst().orElse(null);
        Shown shown = results.get(station);
        if (ready == null) {
            hideResult(station);
            return;
        }
        boolean there = shown != null && shown.display().isValid();
        if (there && shown.item().isSimilar(ready)) {
            return;
        }
        ItemStack one = ready.clone();
        one.setAmount(1);
        Look seen = resultLook.apply(one);
        ItemDisplay display = there ? dress(shown.display(), seen, station)
                : station.block().getWorld().spawn(center(station), ItemDisplay.class, d -> {
                    d.setPersistent(false);
                    dress(d, seen, station);
                });
        results.put(station, new Shown(display, one));
    }

    private static ItemDisplay dress(ItemDisplay display, Look look, Station station) {
        Vector3f at = StationMotion.rest(station.state().kind());
        display.setItemStack(look.item());
        display.setTransformation(look.pose(at.x, at.y, at.z, RESULT_SCALE));
        return display;
    }

    private void hideResult(Station station) {
        Shown shown = results.remove(station);
        if (shown != null) {
            shown.display().remove();
        }
    }

    /** Quita lo que no se guarda en el mundo; también al descargarse el chunk, para no guardar entidades que ya no están. */
    public void hide(Station station) {
        hidePart(station);
        hideResult(station);
    }

    private void hidePart(Station station) {
        ItemDisplay part = parts.remove(station);
        if (part != null) {
            part.remove();
        }
    }

    /** Lleva la pieza a la postura de ese paso, si alguien la está viendo. */
    public void animate(Station station, long step) {
        ItemDisplay part = parts.get(station);
        if (part == null) {
            return;
        }
        if (!part.isValid()) {
            showPart(station); // un /kill se la llevó
        } else if (!part.getTrackedBy().isEmpty()) {
            part.setInterpolationDelay(0);
            part.setTransformation(StationMotion.pose(station.state().kind(), step, SCALE));
        }
    }

    public void remove(Station station) {
        hide(station);
        find(station.block(), List.of(station.block().getChunk().getEntities())).forEach(Entity::remove);
    }

    /** Con las entidades del chunk ya cargadas: borra los modelos sin estación y los repetidos, y repone los que falten. */
    public void reconcile(Collection<? extends Entity> entities, Collection<Station> stations, Function<Block, Optional<Station>> at) {
        Set<Block> seen = new HashSet<>();
        for (Entity entity : entities) {
            if (marked(entity)) {
                Block block = entity.getLocation().getBlock();
                if (at.apply(block).isEmpty() || !seen.add(block)) {
                    entity.remove();
                }
            }
        }
        stations.stream().filter(s -> !s.locked()).forEach(station -> {
            show(station);
            showResult(station);
        });
    }

    private static List<ItemDisplay> find(Block block, List<Entity> entities) {
        return entities.stream().filter(e -> marked(e) && e.isValid() && e.getLocation().getBlock().equals(block))
                .map(ItemDisplay.class::cast).toList();
    }

    private static boolean marked(Entity entity) {
        return entity instanceof ItemDisplay && entity.getPersistentDataContainer().has(MARK, PersistentDataType.BOOLEAN);
    }
}
