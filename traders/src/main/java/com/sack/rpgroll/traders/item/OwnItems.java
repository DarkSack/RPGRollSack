package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.item.OwnItemDef.RecipeDef;
import com.sack.rpgroll.traders.registry.OwnItemSettings;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Los objetos de {@code items.yml}, como ítems. Lo que son lo dice su marca, no el material ni el nombre: cambiarlos en el
 * archivo no deja sin valor los que ya están repartidos.
 */
public final class OwnItems {

    /** Su tipo en Things: {@code traders:moneda_oro}. */
    public static final String TYPE = "traders";
    /** El papel de un encargo: no está en items.yml. */
    public static final String CONTRACT_ID = "contrato";
    public static final NamespacedKey ID = new NamespacedKey("rpgroll-traders", "item");
    public static final NamespacedKey CONTRACT = new NamespacedKey("rpgroll-traders", "contract");

    private final Supplier<OwnItemSettings> settings;
    private final LangManager lang;
    private final Predicate<String> drawn;
    private final Function<Material, ItemStack> blank;
    private final Set<NamespacedKey> recipes = new HashSet<>();

    /** @param drawn ¿sirve el paquete un modelo para ese id? Sin él se vería el cubo negro y rosa */
    public OwnItems(Supplier<OwnItemSettings> settings, LangManager lang, Predicate<String> drawn) {
        this(settings, lang, drawn, ItemStack::of);
    }

    public OwnItems(Supplier<OwnItemSettings> settings, LangManager lang, Predicate<String> drawn,
                    Function<Material, ItemStack> blank) {
        this.settings = settings;
        this.lang = lang;
        this.drawn = drawn;
        this.blank = blank;
    }

    /** El id de su marca, aunque ya no esté en el archivo. */
    public static Optional<String> id(ItemStack stack) {
        return read(stack, ID);
    }

    /** El encargo de ese papel. */
    public static Optional<String> contract(ItemStack stack) {
        return read(stack, CONTRACT);
    }

    private static Optional<String> read(ItemStack stack, NamespacedKey key) {
        return stack == null || !stack.hasItemMeta() ? Optional.empty()
                : Optional.ofNullable(stack.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    public Optional<OwnItemDef> of(ItemStack stack) {
        return id(stack).flatMap(this::def);
    }

    public Optional<OwnItemDef> def(String id) {
        return Optional.ofNullable(settings.get().items().get(id));
    }

    public Collection<String> ids() {
        return settings.get().items().keySet();
    }

    public Optional<ItemStack> create(String id) {
        return def(id).map(def -> stamp(id, def.material(),
                ComponentUtils.parse(def.name()), def.lore().stream().map(ComponentUtils::parse).toList()));
    }

    public ItemStack paper(ContractDef contract) {
        ItemStack paper = stamp(CONTRACT_ID, Material.PAPER, lang.component("item.paper", "contract", contract.name()),
                List.of(lang.component("item.paper_lore")));
        ItemMeta meta = paper.getItemMeta();
        meta.getPersistentDataContainer().set(CONTRACT, PersistentDataType.STRING, contract.id());
        paper.setItemMeta(meta);
        return paper;
    }

    /** Quita los papeles de un encargo que ya se cerró. */
    public static void takePapers(Inventory inventory, String contract) {
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (contract(contents[i]).filter(contract::equals).isPresent()) {
                inventory.setItem(i, null);
            }
        }
    }

    private ItemStack stamp(String id, Material material, Component name, List<Component> lore) {
        ItemStack stack = blank.apply(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plain(name));
        meta.lore(lore.stream().map(OwnItems::plain).toList());
        meta.getPersistentDataContainer().set(ID, PersistentDataType.STRING, id);
        if (drawn.test(id)) {
            meta.setItemModel(new NamespacedKey("rpgroll_traders", id));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private static Component plain(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Pone las recetas del archivo y quita las de antes. */
    public void recipes(Server server) {
        Collection<OwnItemDef> items = settings.get().items().values();
        items.stream().filter(d -> d.recipe() != null).forEach(d -> recipes.add(key(d)));
        recipes.forEach(server::removeRecipe);
        recipes.clear();
        for (OwnItemDef def : items) {
            RecipeDef r = def.recipe();
            if (r == null) {
                continue;
            }
            ItemStack result = create(def.id()).orElseThrow();
            result.setAmount(r.amount());
            ShapedRecipe recipe = new ShapedRecipe(key(def), result);
            recipe.shape(r.shape().toArray(String[]::new));
            r.keys().forEach(recipe::setIngredient);
            server.addRecipe(recipe);
            recipes.add(key(def));
        }
    }

    private static NamespacedKey key(OwnItemDef def) {
        return new NamespacedKey("rpgroll-traders", def.id());
    }
}
