package com.sack.rpgroll.cooking.crop;

import com.google.gson.JsonParser;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.MossyCarpet;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.block.data.type.Wall;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Qué dibujo toca a cada planta, y qué estado de bloque lo enseña. Los reparte {@code tools/cooking/cultivos.py}. */
public final class CropLook {

    /** Etapa desde la que un cultivo alto ocupa también el bloque de encima. */
    public static final int TALL_FROM = 2;
    public static final String TOP = "_top";
    private static final int YOUNG_FROM = 2;
    private static final String SPROUT = "sprout_broad";
    /** Los bloques que hacen de planta. */
    static final Set<Material> CARRIERS = EnumSet.of(Material.TRIPWIRE, Material.PALE_MOSS_CARPET);
    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);
    /** Los que brotan como hierba. */
    private static final Set<String> THIN = Set.of("onion", "garlic", "corn", "cilantro", "oregano", "rice", "oat", "ginger", "cumin");
    private static final Map<String, String> STATES = read();

    private CropLook() {
    }

    public static String look(Crop crop, Plant plant) {
        if (plant.fruit) {
            return known(crop.id() + (plant.ripe() ? "_ripe" : "_fruit"));
        }
        boolean tree = crop.form() == Crop.Form.TREE;
        if (plant.stage == 0 && STATES.containsKey(crop.id() + "_0")) {
            return crop.id() + "_0"; // ni una seta ni un loto brotan como hierba
        }
        if (plant.stage == 0 || tree && plant.stage < YOUNG_FROM) {
            return THIN.contains(crop.id()) ? "sprout_thin" : SPROUT;
        }
        return known(crop.id() + (tree ? "_young" : "_" + plant.stage));
    }

    /** Ese dibujo, o el brote si no hay: un cultivo añadido a mano puede no tener los suyos. */
    static String known(String look) {
        return STATES.containsKey(look) ? look : SPROUT;
    }

    /** Dibujo → bloque con sus propiedades. Los de una planta pequeña pueden repetir el de otra parecida. */
    public static Map<String, String> states() {
        return STATES;
    }

    /**
     * El juego nunca deja desarmado un hilo normal, ni levanta del todo un lado de la alfombra de musgo pálido en su mitad de arriba,
     * que pediría otra mitad de arriba encima: uno así es una planta.
     */
    public static boolean ours(BlockData data) {
        return data instanceof Tripwire wire && wire.isDisarmed() || data instanceof MossyCarpet carpet && !carpet.isBottom()
                && SIDES.stream().anyMatch(side -> carpet.getHeight(side) == Wall.Height.TALL);
    }

    /** Los de la 0.2.0 se escribieron sin bloque: son del hilo. */
    private static String block(String state) {
        return state.contains("[") ? state : "tripwire[" + state + "]";
    }

    private static Map<String, String> read() {
        Map<String, String> out = new LinkedHashMap<>();
        try (InputStream in = CropLook.class.getResourceAsStream("/crop_states.json")) {
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().asMap()
                    .forEach((look, state) -> out.put(look, block(state.getAsString())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(out);
    }
}
