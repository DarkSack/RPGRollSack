package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.mobs.gui.MenuPrompts;
import com.sack.rpgroll.mobs.gui.MobMenus;
import com.sack.rpgroll.mobs.gui.Strip;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Lo que comparten los editores de una criatura: el relleno, los botones, «Volver» y las preguntas por chat. */
abstract class EditorMenu extends InventoryGUI {

    final ChatPromptManager prompts;
    final LangManager lang;
    final Runnable onBack;
    private final int backSlot;

    EditorMenu(Player player, String background, Component title, int size, int backSlot, ChatPromptManager prompts,
            Runnable onBack) {
        super(player, MobMenus.title(background, title), size);
        this.prompts = prompts;
        this.lang = prompts.lang();
        this.onBack = onBack;
        this.backSlot = backSlot;
    }

    /** Lo propio de cada editor; el relleno y «Volver» ya están puestos. */
    abstract void draw();

    /** Un clic en cualquier casilla menos «Volver»; el evento ya está cancelado. */
    abstract void click(InventoryClickEvent event, int slot);

    @Override
    public final void build() {
        clear();
        fill(MobMenus.filler());
        setItem(backSlot, MobMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back_button"))));
        draw();
    }

    @Override
    public final void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getSlot() == backSlot) {
            onBack.run();
        } else {
            click(event, event.getSlot());
        }
    }

    static ItemStack item(Material material, Component name, Component... lore) {
        return new ItemBuilder(material).setName(name).setLore(lore).build();
    }

    /** Un botón cuyo dibujo va en el fondo. */
    void button(int slot, Material material, Component name, Component... lore) {
        setItem(slot, MobMenus.button(item(material, name, lore)));
    }

    /** Pregunta por chat y pasa a {@code action} lo que entienda {@code parser}; el menú se reabre solo. */
    <T> void ask(String key, Function<String, T> parser, Consumer<T> action) {
        MenuPrompts.ask(prompts, player, key, parser, action);
    }

    /** Como {@link #ask}, pero Mayús + clic lo vacía: {@code parser} recibe "". */
    <T> void askOrClear(InventoryClickEvent event, String key, Function<String, T> parser, Consumer<T> action) {
        MenuPrompts.askOrClear(event, prompts, key, parser, action);
    }

    void drawStrip(Strip strip, int size, IntFunction<ItemStack> icon) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            int index = strip.index(slot, size);
            if (index >= 0) {
                setItem(slot, icon.apply(index));
            } else if (strip.isMore(slot, size)) {
                setItem(slot, MobMenus.drawn(item(Material.ARROW, lang.component("gui.common.more", "count", size)),
                        "next"));
            }
        }
    }

    /** Mayús + clic quita uno; la última casilla pasa a los siguientes. Falso si {@code slot} no es de la fila. */
    boolean clickStrip(InventoryClickEvent event, Strip strip, int size, IntConsumer remove) {
        int index = strip.index(event.getSlot(), size);
        if (index >= 0) {
            if (event.isShiftClick()) {
                remove.accept(index);
                build();
            }
            return true;
        }
        if (strip.isMore(event.getSlot(), size)) {
            strip.more(size);
            build();
            return true;
        }
        return false;
    }

    /** Lo que suma cada clic: {@code small} o, con Mayús, {@code large}; el derecho resta. */
    static double delta(ClickType click, double small, double large) {
        return switch (click) {
            case LEFT -> small;
            case SHIFT_LEFT -> large;
            case RIGHT -> -small;
            case SHIFT_RIGHT -> -large;
            default -> 0;
        };
    }

    /** «3» y «0.5», no «3.0». */
    static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
