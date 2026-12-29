package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** La caja de texto del juego: sale encima del menú abierto, sin cerrarlo, y al acabar el jugador vuelve a él. */
public final class TextDialog {
    static final int MAX = 64;
    private static final String KEY = "query";

    private TextDialog() {}

    /** Pide un texto sin cerrar el menú. */
    @FunctionalInterface public interface Ask {
        /**
         * @param title   clave del título; con {@code .prompt} y {@code .go}, lo que se pide y el botón
         * @param current lo que ya sale escrito
         * @param then    en el hilo principal; si vuelve sin aceptar, no se llama
         */
        void text(Player player, String title, ItemStack icon, String current, Consumer<String> then);
    }

    /**
     * @param icon lo que se dibuja arriba
     * @param main el hilo principal
     * @param then recibe lo escrito, vacío si lo borró; si vuelve sin aceptar, no se llama
     */
    static void show(Player player, LangManager lang, String title, String prompt, String go, ItemStack icon, String current, Executor main,
            Consumer<String> then) {
        ActionButton accept = ActionButton.builder(lang.component(go)).action(DialogAction.customClick(
                (answer, who) -> main.execute(() -> then.accept(clean(answer.getText(KEY)))), ClickCallback.Options.builder().uses(1).build())).build();
        ActionButton back = ActionButton.builder(lang.component("menu.indexer.search_back")).build();
        player.showDialog(Dialog.create(f -> f.empty()
                .base(DialogBase.builder(lang.component(title))
                        .pause(false)
                        .body(List.of(DialogBody.item(icon).showTooltip(false).build()))
                        .inputs(List.of(DialogInput.text(KEY, lang.component(prompt)).maxLength(MAX).initial(clean(current)).build()))
                        .build())
                .type(DialogType.confirmation(accept, back))));
    }

    /** Lo de {@link Ask#text}. */
    public static Ask ask(LangManager lang, Executor main) {
        return (p, title, icon, current, then) -> show(p, lang, title + ".title", title + ".prompt", title + ".go", icon, current, main, then);
    }

    /** Lo manda el cliente: puede faltar o pasarse del largo. */
    static String clean(String text) {
        String t = text == null ? "" : text.strip();
        return t.length() <= MAX ? t : t.substring(0, MAX);
    }
}
