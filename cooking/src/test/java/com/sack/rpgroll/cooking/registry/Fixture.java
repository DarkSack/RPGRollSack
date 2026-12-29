package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Recetas y carpetas de contenido para las pruebas. */
public final class Fixture {

    private Fixture() {
    }

    /** {@code own("flour")} es de Cooking; {@code own("mc:egg")}, de Minecraft. */
    public static ItemRef own(String id) {
        return id.startsWith("mc:") ? new ItemRef("minecraft", id.substring(3)) : new ItemRef("rpgcooking", id);
    }

    /** Una receta de la tabla de cortar; cada ingrediente puede llevar {@code *cantidad}. */
    public static Recipe recipe(String id, int amount, String... parts) {
        List<Part> list = Arrays.stream(parts).map(p -> {
            String[] x = p.split("\\*");
            return new Part(List.of(own(x[0])), x.length > 1 ? Integer.parseInt(x[1]) : 1);
        }).toList();
        return new Recipe(id, StationKind.BOARD, list, 0, 0, own(id), amount, 20, Heat.NONE, null, null, null, 0, null, null);
    }

    public static ContentRegistry load(Path folder, String file, String yaml) throws IOException {
        write(folder, file, yaml);
        return ContentRegistry.load(folder, ref -> ref.type().equals("minecraft"));
    }

    public static void write(Path folder, String file, String yaml) throws IOException {
        Path target = folder.resolve(file);
        Files.createDirectories(target.getParent());
        Files.writeString(target, yaml);
    }
}
