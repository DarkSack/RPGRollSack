package com.sack.rpgroll.crates.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.crates.core.CrateAction;
import com.sack.rpgroll.crates.core.CrateReward;
import com.sack.rpgroll.crates.core.ItemMaterials;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** Lo que se escribe por chat en los menús. Lo que no se entiende es un {@link Invalid} con su mensaje. */
final class ChatFormats {

    private static final int MAX_AMOUNT = 6400; // como /crate givekey

    /** La clave del mensaje de {@code lang/} que explica el fallo. */
    static final class Invalid extends RuntimeException {
        Invalid(String key) {
            super(key);
        }
    }

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (Invalid e) {
            lang.send(player, e.getMessage());
            return;
        }
        action.accept(value);
    }

    /** Un id nuevo es también el nombre de su archivo: sin barras ni puntos, y sin «_» delante, que no se carga. */
    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (!id.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*")) {
            throw new Invalid("browser.invalid_id");
        }
        return id;
    }

    static Material material(String line) {
        return item(line, "editor.invalid_material");
    }

    /** {@code id;nombre;material;peso;item-material,cantidad}. Sin mensaje propio: la ruleta ya dice qué ha tocado. */
    static CrateReward reward(String line) {

        String[] parts = line.split(";", -1);

        if (parts.length != 5 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new Invalid("editor.invalid_format");
        }

        Material icon = item(parts[2], "editor.invalid_icon_material");
        double weight;

        try {
            weight = Double.parseDouble(parts[3].trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new Invalid("editor.invalid_weight");
        }

        if (!(weight > 0) || Double.isInfinite(weight)) {
            throw new Invalid("editor.invalid_weight");
        }

        String[] prize = parts[4].split(",", -1);
        Material given = item(prize[0], "editor.invalid_prize");
        String amount = prize.length == 1 ? "1" : prize[1].trim();

        if (prize.length > 2 || !amount.matches("\\d{1,4}") || Integer.parseInt(amount) < 1
                || Integer.parseInt(amount) > MAX_AMOUNT) {
            throw new Invalid("editor.invalid_prize");
        }

        return new CrateReward(parts[0].trim(), parts[1].trim(), icon, List.of(), weight, false,
                List.of(new CrateAction(CrateAction.CrateActionType.GIVE_ITEM, given.name() + "," + amount)));
    }

    private static Material item(String name, String invalidKey) {
        Material material = ItemMaterials.named(name);
        if (material == null) {
            throw new Invalid(invalidKey);
        }
        return material;
    }
}
