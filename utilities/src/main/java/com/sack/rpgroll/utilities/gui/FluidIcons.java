package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.FluidHandler;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.fluid.Buckets;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.fluid.FluidDef;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Los depósitos en los menús: su icono y el clic con un cubo.
 *
 * @param fluids   los de fluids.yml; se piden en cada uso, como {@code items} y {@code language}
 * @param language el idioma del servidor, para el nombre de los fluidos
 * @param emptying lo que se tira
 * @param learned  un jugador metió o sacó su experiencia: su archivo y ese dispositivo se guardan a la vez
 */
public record FluidIcons(LangManager lang, Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items, Stacks stacks,
                         Supplier<String> language, Emptying emptying, BiConsumer<Player, Device> learned) {
    private static final String NAMESPACE = "rpgroll_utilities";

    /** El depósito de un dispositivo, con lo que hace un clic en él. */
    public ItemStack tank(Device d, int tank) {
        if (experience(d, tank)) return tank(d.fluids, tank, "menu.fluid.xp_hint");
        return d.fluids.amount(tank) == 0 ? tank(d.fluids, tank, "menu.fluid.hint")
                : tank(d.fluids, tank, "menu.fluid.hint", "menu.fluid.empty_hint");
    }

    /** Si lo que se mete y se saca con un clic es la experiencia del jugador, y no cubos. */
    private static boolean experience(Device d, int tank) {
        String held = d.fluids.fluid(tank);
        return held == null ? d.type instanceof TankType t && Experience.FLUID.equals(t.only())
                || d.type instanceof WorkMachine m && m.experience() && d.fluids.role(tank) != FluidRole.OUTPUT
                : held.equals(Experience.FLUID);
    }

    /** «Agua: 4,000 / 8,000 mB». */
    Component contents(FluidHandler f, int tank) {
        String id = f.fluid(tank);
        return lang.component("menu.fluid.tank", "fluid", id == null ? lang.raw("menu.fluid.empty") : name(id),
                "amount", UtilitiesItems.number(f.amount(tank)), "capacity", UtilitiesItems.number(f.capacity(tank)));
    }

    /** Un depósito, del color de su fluido. */
    ItemStack tank(FluidHandler f, int tank, String... hints) {
        String id = f.fluid(tank);
        ItemStack icon = new ItemBuilder(Material.PAPER).setName(contents(f, tank))
                .setLore(java.util.Arrays.stream(hints).map(h -> (Component) lang.component(h)).toList()).build();
        return paint(icon, id);
    }

    /** Un botón que elige un líquido; null = cualquiera. Su texto es {@code key} y la ayuda, {@code key_hint}. */
    ItemStack choice(String key, String id) {
        return paint(new ItemBuilder(Material.PAPER).setName(lang.component(key, "fluid", id == null ? lang.raw("menu.fluid.any") : name(id)))
                .setLore(List.of(lang.component(key + "_hint"))).build(), id);
    }

    /** El ítem que enseña el recetario, con solo el nombre: siempre igual, así se sigue de una receta a otra. */
    public ItemStack item(String id) {
        return paint(new ItemBuilder(Material.PAPER).setName(lang.component("recipe_viewer.fluid", "fluid", name(id))).build(), id);
    }

    /** El modelo del depósito, del color del fluido; vacío si {@code id} es null. */
    private ItemStack paint(ItemStack icon, String id) {
        FluidDef def = fluids.get().get(id);
        Color color = def == null ? Color.GRAY : Color.fromRGB(def.color());
        icon.editMeta(m -> {
            m.setItemModel(new NamespacedKey(NAMESPACE, id == null ? "fluid_empty" : "fluid"));
            if (id != null) {
                CustomModelDataComponent data = m.getCustomModelDataComponent();
                data.setColors(List.of(color)); // el tinte del modelo; con dyed_color saldría además «Teñido»
                m.setCustomModelDataComponent(data);
            }
        });
        return icon;
    }

    /** El nombre de un fluido; uno que ya no está en fluids.yml sale como «?». */
    private String name(String id) {
        FluidDef def = fluids.get().get(id);
        return def == null ? lang.raw("menu.fluid.unknown") : def.name(language.get());
    }

    /** Cómo se llama lo que da una receta. */
    Component output(UtilRecipe r) {
        return name(r.shownOutputs().get(0));
    }

    private Component name(Part p) {
        return TableMenu.name(stacks, items.get().icon(p), p.key());
    }

    /** Los fluidos y las salidas con suerte de una receta, para los recetarios. */
    public List<Component> notes(UtilRecipe r) {
        List<Component> out = new ArrayList<>();
        fluids(out, "recipe_viewer.fluid_in", r.fluidInputs());
        fluids(out, "recipe_viewer.catalyst", r.catalyst());
        fluids(out, "recipe_viewer.fluid_out", r.fluidOutputs());
        for (UtilRecipe.Extra e : r.extras()) {
            out.add(lang.component("recipe_viewer.extra", "item", name(new Part(e.key(), 1)), "amount", e.amount(),
                    "chance", new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(e.chance() * 100)));
        }
        return out;
    }

    private void fluids(List<Component> out, String key, Map<String, Long> amounts) {
        new TreeMap<>(amounts).forEach((id, n) -> out.add(lang.component(key, "fluid", name(id), "amount", UtilitiesItems.number(n))));
    }

    /**
     * Un clic sencillo con un cubo en el cursor o, con experiencia, uno con el cursor vacío: izquierdo mete, derecho saca y
     * con Mayús, todo. Mayús y derecho con el cursor vacío, dos veces, tira lo que no es experiencia. Dice si pasó algo. El evento ya viene cancelado y el menú, validado.
     */
    boolean click(InventoryClickEvent event, Player player, Device device, int tank) {
        ClickType c = event.getClick();
        if (experience(device, tank) && (c == ClickType.LEFT || c == ClickType.RIGHT || c == ClickType.SHIFT_LEFT
                || c == ClickType.SHIFT_RIGHT)) {
            if (!stacks.empty(event.getCursor()) || !Experience.click(player, device.fluids, tank, c.isLeftClick(), c.isShiftClick())) {
                return false;
            }
            device.markDirty();
            learned.accept(player, device);
            return true;
        }
        if (c == ClickType.SHIFT_RIGHT && stacks.empty(event.getCursor()) && device.fluids.amount(tank) > 0) {
            String what = name(device.fluids.fluid(tank));
            String amount = UtilitiesItems.number(device.fluids.amount(tank));
            boolean thrown = emptying.click(player, device, tank);
            lang.send(player, thrown ? "menu.fluid.emptied" : "menu.fluid.empty_ask", "fluid", what, "amount", amount);
            return thrown;
        }
        if (c != ClickType.LEFT && c != ClickType.RIGHT) {
            return false;
        }
        Buckets.Click after = Buckets.click(device, tank, event.getCursor(), fluids.get(), items.get());
        if (after == null) {
            return false;
        }
        player.setItemOnCursor(after.cursor());
        if (after.extra() != null) {
            player.getInventory().addItem(after.extra()).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
        return true;
    }
}
