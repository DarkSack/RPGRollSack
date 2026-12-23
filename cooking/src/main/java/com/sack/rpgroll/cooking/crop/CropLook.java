package com.sack.rpgroll.cooking.crop;

import com.google.gson.JsonParser;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Tripwire;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Qué dibujo toca a cada planta, y qué estado del hilo lo enseña. Los reparte {@code tools/cooking/cultivos.py}. */
public final class CropLook {

    /** Etapa desde la que un cultivo alto ocupa también el bloque de encima. */
    public static final int TALL_FROM = 2;
    public static final String TOP = "_top";
    private static final int YOUNG_FROM = 2;
    private static final String SPROUT = "sprout_broad";
    /** Los que brotan como hierba. */
    private static final Set<String> THIN = Set.of("onion", "garlic", "corn", "cilantro", "oregano");
    private static final Map<String, String> STATES = read();

    private CropLook() {
    }

    public static String look(Crop crop, Plant plant) {
        if (plant.fruit) {
            return known(crop.id() + (plant.ripe() ? "_ripe" : "_fruit"));
        }
        boolean tree = crop.form() == Crop.Form.TREE;
        if (plant.stage == 0 || tree && plant.stage < YOUNG_FROM) {
            return THIN.contains(crop.id()) ? "sprout_thin" : SPROUT;
        }
        return known(crop.id() + (tree ? "_young" : "_" + plant.stage));
    }

    /** Ese dibujo, o el brote si no hay: un cultivo añadido a mano puede no tener los suyos. */
    static String known(String look) {
        return STATES.containsKey(look) ? look : SPROUT;
    }

    /** Dibujo → propiedades del hilo. */
    public static Map<String, String> states() {
        return STATES;
    }

    /** El juego nunca deja desarmado un hilo normal: uno así es una planta. */
    public static boolean ours(BlockData data) {
        return data instanceof Tripwire wire && wire.isDisarmed();
    }

    private static Map<String, String> read() {
        Map<String, String> out = new LinkedHashMap<>();
        try (InputStream in = CropLook.class.getResourceAsStream("/crop_states.json")) {
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().asMap()
                    .forEach((look, state) -> out.put(look, state.getAsString()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(out);
    }
}
