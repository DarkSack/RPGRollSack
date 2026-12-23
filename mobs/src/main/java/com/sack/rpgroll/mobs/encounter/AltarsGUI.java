package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.mobs.gui.MobMenus;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** /altares: los jefes a la izquierda; del que se pulse, la forma de su altar y su ofrenda a la derecha. */
public final class AltarsGUI extends InventoryGUI {

    public static final String BACKGROUND = "altares";
    static final int SIZE = 54;
    /** Cuatro filas de cuatro. */
    static final int[] LIST = {9, 10, 11, 12, 18, 19, 20, 21, 27, 28, 29, 30, 36, 37, 38, 39};
    /** Las nueve casillas del altar, visto desde arriba. */
    static final int[] ALTAR = {14, 15, 16, 23, 24, 25, 32, 33, 34};
    static final int CENTER = 24;
    static final int[] CORNERS = {14, 16, 32, 34};
    static final int OFFERING = 42;
    static final int PREVIOUS = 45;
    static final int NEXT = 48;
    private static final int MAX_BIOMES = 4;

    private final EncounterService service;
    private final Offerings offerings;
    private final LangManager lang;
    private final List<EncounterDefinition> altars;
    private int page;
    private int selected;

    public AltarsGUI(Player player, EncounterService service, EncounterManager altars, Offerings offerings,
            LangManager lang) {
        super(player, MobMenus.altars().title(BACKGROUND, lang.component("boss.menu.title")), SIZE);
        this.service = service;
        this.offerings = offerings;
        this.lang = lang;
        this.altars = altars.getAll().stream().sorted(Comparator.comparing(EncounterDefinition::id)).toList();
    }

    @Override
    public void build() {

        fill(MobMenus.altarsFiller());
        for (int slot : LIST) {
            setItem(slot, null);
        }
        for (int slot : ALTAR) {
            setItem(slot, null);
        }
        setItem(OFFERING, null);

        for (int i = 0; i < LIST.length && page * LIST.length + i < altars.size(); i++) {
            EncounterDefinition altar = altars.get(page * LIST.length + i);
            setItem(LIST[i], item(material(altar.icon()), ComponentUtils.parse(service.name(altar)),
                    lore(lang, altar, offerings.name(altar), service.cooldowns().left(player, altar))));
        }
        if (selected < altars.size()) {
            EncounterDefinition altar = altars.get(selected);
            setItem(CENTER, item(material(altar.center()), null, List.of(lang.component("boss.menu.center"))));
            for (int slot : CORNERS) {
                setItem(slot, item(material(altar.corners()), null, List.of(lang.component("boss.menu.corner"))));
            }
            ItemStack offering = offerings.of(altar);
            if (offering != null) {
                setItem(OFFERING, offering);
            }
        }
        if (page > 0) {
            setItem(PREVIOUS, MobMenus.altarsArrow(item(Material.ARROW, lang.component("boss.menu.previous"), List.of()),
                    "previous"));
        }
        if ((page + 1) * LIST.length < altars.size()) {
            setItem(NEXT, MobMenus.altarsArrow(item(Material.ARROW, lang.component("boss.menu.next"), List.of()), "next"));
        }
    }

    /** Dónde, cuándo, con qué y cuánto falta. */
    static List<Component> lore(LangManager lang, EncounterDefinition altar, Component offering, long cooldownLeft) {

        List<Component> lore = new ArrayList<>();
        if (altar.biomes().isEmpty()) {
            lore.add(lang.component("boss.menu.anywhere"));
        } else {
            List<Component> names = new ArrayList<>(altar.biomes().stream().sorted().limit(MAX_BIOMES)
                    .map(biome -> (Component) Component.translatable("biome.minecraft." + biome.replace(':', '.')))
                    .toList());
            if (altar.biomes().size() > MAX_BIOMES) {
                names.add(Component.text("…"));
            }
            lore.add(lang.component("boss.menu.biomes", "biomes",
                    Component.join(JoinConfiguration.commas(true), names)));
        }
        if (!altar.regions().isEmpty()) {
            lore.add(lang.component("boss.menu.regions", "regions", String.join(", ", altar.regions())));
        }
        if (altar.maxY() != null) {
            lore.add(lang.component("boss.menu.below", "y", altar.maxY()));
        }
        if (altar.minY() != null) {
            lore.add(lang.component("boss.menu.above", "y", altar.minY()));
        }
        if (altar.time() != EncounterDefinition.Time.ANY) {
            lore.add(lang.component(altar.time() == EncounterDefinition.Time.DAY ? "boss.menu.day" : "boss.menu.night"));
        }
        lore.add(lang.component("boss.menu.offering", "amount", altar.offeringAmount(), "item", offering));
        lore.add(cooldownLeft > 0 ? lang.component("boss.menu.waiting", "minutes", EncounterService.minutes(cooldownLeft))
                : lang.component("boss.menu.ready"));
        lore.add(lang.component("boss.menu.click"));
        return lore;
    }

    private static Material material(String name) {
        Material material = Material.matchMaterial(name);
        return material == null || !material.isItem() ? Material.BARRIER : material;
    }

    /** {@code name} nulo = el del propio ítem. */
    private static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack item = ItemStack.of(material);
        ItemMeta meta = item.getItemMeta();
        if (name != null) {
            meta.displayName(plain(name));
        }
        meta.lore(lore.stream().map(AltarsGUI::plain).toList());
        item.setItemMeta(meta);
        return item;
    }

    private static Component plain(Component text) {
        return text.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == PREVIOUS && page > 0) {
            page--;
            build();
        } else if (slot == NEXT && (page + 1) * LIST.length < altars.size()) {
            page++;
            build();
        }
        for (int i = 0; i < LIST.length; i++) {
            if (LIST[i] == slot && page * LIST.length + i < altars.size()) {
                selected = page * LIST.length + i;
                build();
            }
        }
    }

}
