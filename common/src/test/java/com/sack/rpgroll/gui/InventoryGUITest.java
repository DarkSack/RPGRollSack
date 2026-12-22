package com.sack.rpgroll.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Los menús dibujados con el paquete del jar, según lo tenga o no quien los abre. */
class InventoryGUITest {

    private static final Component PLAIN = Component.text("Menú");

    @TempDir
    Path srpData;

    private final Player player = mock(Player.class);
    private final Plugin srp = mock(Plugin.class);
    private final Inventory inventory = mock(Inventory.class);
    private final ItemStack drawn = mock(ItemStack.class);
    private final ItemStack plain = mock(ItemStack.class);
    private final ItemMeta meta = mock(ItemMeta.class);

    @BeforeEach
    void setUp() throws IOException {
        when(srp.isEnabled()).thenReturn(true);
        when(srp.getDataFolder()).thenReturn(srpData.toFile());
        when(player.hasResourcePack()).thenReturn(true);
        when(drawn.getItemMeta()).thenReturn(meta);
        when(drawn.clone()).thenReturn(plain);
        when(meta.hasItemModel()).thenReturn(true);
        when(meta.getItemModel()).thenReturn(new NamespacedKey("rpgroll_prueba", "menus/invisible"));
        MenuSkin.register("prueba", MenuSkin.of("auto", "rpgroll_prueba:menus", true));
        Files.createDirectories(srpData.resolve("build"));
        pack("inicio");
    }

    @AfterEach
    void tearDown() {
        MenuSkin.register("prueba", null);
    }

    @Test
    void whoHasThePackSeesTheDrawing() {
        opensWith("inicio", drawnTitle("inicio"), drawn);
    }

    @Test
    void whoRejectsThePackSeesTheChest() {
        when(player.hasResourcePack()).thenReturn(false);
        opensWith("inicio", PLAIN, plain);
        verify(meta).setItemModel(null);
    }

    /** Entre instalar el módulo y el primer /srp publish, el zip no trae sus fondos; build/merged se adelanta. */
    @Test
    void untilThePackHasTheBackgroundEveryoneSeesTheChest() throws IOException {
        Path merged = srpData.resolve("build/merged/assets/rpgroll_prueba/font/menus/nuevo.json");
        Files.createDirectories(merged.getParent());
        Files.createFile(merged);
        opensWith("nuevo", PLAIN, plain);

        pack("inicio", "nuevo");
        opensWith("nuevo", drawnTitle("nuevo"), drawn);
    }

    @Test
    void aPackWrittenByHandIsAlwaysDrawn() {
        when(player.hasResourcePack()).thenReturn(false);
        MenuSkin.register("prueba", MenuSkin.of("rpgroll_prueba:menus", "rpgroll_prueba:menus", false));
        opensWith("inicio", drawnTitle("inicio"), drawn);
    }

    @Test
    void itemsFromOtherPacksKeepTheirModel() {
        when(player.hasResourcePack()).thenReturn(false);
        when(meta.getItemModel()).thenReturn(new NamespacedKey("sackito", "espada"));
        opensWith("inicio", PLAIN, drawn);
    }

    private void pack(String... menus) throws IOException {
        Path zip = srpData.resolve("build/resourcepack.zip");
        long before = zip.toFile().lastModified();
        try (var out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String menu : menus) {
                out.putNextEntry(new ZipEntry("assets/rpgroll_prueba/font/menus/" + menu + ".json"));
            }
        }
        Files.setLastModifiedTime(zip, FileTime.fromMillis(before + 60_000)); // dos en el mismo milisegundo
    }

    private static Component drawnTitle(String id) {
        return MenuSkin.get("prueba").title(id, PLAIN);
    }

    private void opensWith(String id, Component title, ItemStack item) {
        PluginManager plugins = mock(PluginManager.class);
        when(plugins.getPlugin("SackResourcePack")).thenReturn(srp);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), any(Component.class))).thenReturn(inventory);
            new Menu(player, drawnTitle(id)).setItem(4, drawn);
            bukkit.verify(() -> Bukkit.createInventory(null, 27, title));
        }
        verify(inventory).setItem(4, item);
    }

    private static final class Menu extends InventoryGUI {
        Menu(Player player, Component title) {
            super(player, title, 27);
        }

        @Override
        public void build() {
        }

        @Override
        public void handleClick(InventoryClickEvent event) {
        }
    }
}
