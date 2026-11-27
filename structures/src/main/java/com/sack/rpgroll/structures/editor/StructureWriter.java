package com.sack.rpgroll.structures.editor;

import com.sack.rpgroll.structures.config.WorkbenchSettings.Size;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Escribe el YAML de un borrador del editor, lo retoca desde los menús y lo publica. */
public final class StructureWriter {

    private static final Pattern DRAFT_LINE = Pattern.compile("(?m)^draft:[^\\r\\n]*");

    private StructureWriter() {
    }

    /**
     * YAML de borrador que {@code StructureLoader} lee sin problemas: nombre = id en los tres idiomas, el
     * esquemático, los materiales en el orden dado y {@code draft: true}. El admin lo retoca antes de publicar.
     */
    public static YamlConfiguration draft(String id, String schematicFile, Map<String, Integer> materials, int tier,
                                          String category) {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of("Borrador del editor (/structuresadmin create o import).",
                "Revisa nombre, icono y materiales; luego /structuresadmin publish " + id + "."));
        Map<String, String> names = new LinkedHashMap<>();
        names.put("es", id);
        names.put("en", id);
        names.put("pt", id);
        y.set("name", names);
        y.set("category", category);
        y.set("tier", tier);
        y.set("schematic", schematicFile);
        y.set("icon", materials.isEmpty() ? "minecraft:paper" : materials.keySet().iterator().next());
        List<Map<String, Object>> mats = new ArrayList<>();
        materials.forEach((item, amount) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("item", item);
            m.put("amount", amount);
            mats.add(m);
        });
        y.set("materials", mats);
        y.set("build.mode", "progressive");
        y.set("build.order", "bottom_up");
        y.set("draft", true);
        return y;
    }

    /** Deja {@code draft: false}; el resto del archivo (comentarios incluidos) queda igual byte a byte. */
    public static void publish(File yml) throws IOException {
        String text = Files.readString(yml.toPath(), StandardCharsets.UTF_8);
        Matcher m = DRAFT_LINE.matcher(text);
        String out = m.find() ? m.replaceFirst("draft: false")
                : text + (text.isEmpty() || text.endsWith("\n") ? "" : "\n") + "draft: false\n";
        Files.writeString(yml.toPath(), out, StandardCharsets.UTF_8);
    }

    /**
     * Cambia una clave de {@code yml} y lo guarda al momento ({@code value} null la quita); el resto de claves queda.
     * Un archivo que no se puede leer no se pisa: se lanza el error y queda como estaba.
     */
    public static void set(File yml, String key, Object value) throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(yml);
        } catch (InvalidConfigurationException e) {
            throw new IOException(yml.getName() + " no se puede leer: " + e.getMessage(), e);
        }
        y.set(key, value);
        y.save(yml);
    }

    /** El nivel más bajo cuya caja máxima la contiene (tal cual o girada 90°, como valida el cargador). */
    public static Optional<WorkbenchTier> tierFor(Size size, Map<WorkbenchTier, Size> max) {
        for (WorkbenchTier t : WorkbenchTier.values()) {
            if (fits(size, max.get(t))) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    /** {@code size} cabe en {@code max} tal cual o girada 90°, como valida el cargador; sin {@code max}, no. */
    public static boolean fits(Size size, Size max) {
        return max != null && (max.fits(size) || max.fits(new Size(size.length(), size.height(), size.width())));
    }
}
