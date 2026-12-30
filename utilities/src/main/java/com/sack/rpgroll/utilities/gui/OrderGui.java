package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import com.sack.rpgroll.utilities.order.Asks;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Lo común de los menús para pedir desde una terminal: siguen leyendo su red y se cierran si ya no se puede usar. */
public abstract class OrderGui extends InventoryGUI implements DeviceGui, IndexerMenus.Live {
    /**
     * Lo que necesitan de su plugin.
     *
     * @param text      por lo que se busca y se ordena una clave, en el idioma del jugador
     * @param station   el icono de una mesa o una máquina, o null
     * @param canUse    quién puede usar un procesador
     * @param most      unidades de un pedido
     * @param perSecond fabricaciones de un procesador
     * @param fluid     el nombre de un líquido
     */
    public record Kit(Orders orders, Asks asks, Supplier<Ways> ways, Supplier<RecipeItems> items, Stacks stacks, IndexerMenus menus, TerminalAccess rights,
                      TextDialog.Ask ask, IndexerMenu.Ask search, BiFunction<Player, String, String> text, Function<String, ItemStack> station,
                      BiPredicate<Player, Device> canUse, IntSupplier most, IntSupplier perSecond,
                      UnaryOperator<String> fluid) {}

    /** @param gone por qué ya no puede usar la terminal, o null; {@code back}, a dónde se vuelve */
    record Place(Player player, Device terminal, LangManager lang, Session session, Kit kit, Function<Player, String> gone, Runnable back) {
        Place back(Runnable to) { return new Place(player, terminal, lang, session, kit, gone, to); }
    }

    /** Ticks entre dos vueltas de lectura, y entre dos veces que se mira si aún puede tenerlo abierto. */
    private static final int AGAIN = 20;
    private static final int CHECK = 10;

    final Place at;
    final Device terminal;
    final LangManager lang;
    final Session session;
    final Kit kit;
    private long next;
    private long check;

    OrderGui(Place at, String id, Component title, int size) {
        super(at.player(), MenuSkin.get(MainMenu.MODULE).title(id, title), size);
        this.at = at;
        this.terminal = at.terminal();
        this.lang = at.lang();
        this.session = at.session();
        this.kit = at.kit();
    }

    @Override
    public Device device() {
        return terminal;
    }

    @Override
    public void open() {
        super.open();
        kit.menus().opened(this);
    }

    @Override
    public void watching(boolean in) {
        if (terminal.type instanceof IndexerType t) t.watch(terminal, in);
    }

    @Override
    public boolean tick(long now, long nanos) {
        if (!showing()) {
            return false;
        }
        if (now >= check) {
            check = now + CHECK;
            if (gone()) {
                return false;
            }
        }
        if (now >= next && session.step(nanos)) {
            next = now + AGAIN;
            read();
        }
        return true;
    }

    /** Acaba de leerse otra vez lo que hay. */
    void read() {
    }

    boolean showing() {
        return GUIListener.getActiveGUI(player) == this;
    }

    boolean gone() {
        String why = at.gone().apply(player);
        if (why == null && !kit.rights().may(player, terminal, TerminalAccess.Right.ORDER)) {
            why = "menu.plan.why.no_permission";
        }
        if (why == null) {
            return false;
        }
        lang.send(player, why);
        close();
        return true;
    }

    /** Vuelve a él desde una caja de texto o desde otro menú. */
    void again() {
        if (showing()) build();
        else if (player.isConnected() && !gone()) open();
    }

    void fill(int from) {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = from; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
    }

    ItemStack button(Material icon, String key, Object... args) {
        return new ItemBuilder(icon).setName(lang.component(key, args)).setLore(List.of(lang.component(key + "_hint", args))).build();
    }

    ItemStack arrow(String key) {
        return new ItemBuilder(Material.ARROW).setName(lang.component(key)).build();
    }

    ItemStack thing(String key, long amount, List<Component> lore) {
        return thing(kit, key, amount, lore);
    }

    /** El objeto de verdad, con eso debajo: el cliente pone su nombre en el idioma del jugador. */
    static ItemStack thing(Kit kit, String key, long amount, List<Component> lore) {
        ItemStack one = kit.items().get().icon(new Part(key, 1));
        if (kit.stacks().empty(one)) { // de una receta que ya no está
            return new ItemBuilder(Material.PAPER).setName(Component.text(key)).setLore(lore).build();
        }
        ItemStack icon = kit.stacks().withAmount(one, (int) Math.clamp(amount, 1, kit.stacks().maxStack(one)));
        ItemMeta meta = icon.getItemMeta();
        List<Component> all = new ArrayList<>();
        if (meta.hasLore() && meta.lore() != null) all.addAll(meta.lore());
        all.addAll(lore);
        meta.lore(all);
        icon.setItemMeta(meta);
        return icon;
    }

    static Component name(Kit kit, String key) {
        return name(kit.items().get(), kit.stacks(), key);
    }

    public static Component name(RecipeItems items, Stacks stacks, String key) {
        return TableMenu.name(stacks, items.icon(new Part(key, 1)), key);
    }

    /** «1:05» o «2:03:09». */
    static String time(long seconds) {
        return seconds >= 3_600 ? String.format("%d:%02d:%02d", seconds / 3_600, seconds / 60 % 60, seconds % 60) : String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
