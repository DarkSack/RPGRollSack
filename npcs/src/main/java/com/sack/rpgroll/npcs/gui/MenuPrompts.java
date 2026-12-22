package com.sack.rpgroll.npcs.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Preguntas por chat desde un menú: lo cierra para poder escribir y lo vuelve a abrir con la respuesta, también al
 * cancelar. Quien responde no tiene que reabrirlo. Igual que el de RPGRoll-Quests.
 */
public class MenuPrompts extends ChatPromptManager {

    private final Plugin plugin;
    // Se escribe en el hilo principal y se lee en el del chat (asíncrono).
    private final Map<UUID, InventoryGUI> waiting = new ConcurrentHashMap<>();

    public MenuPrompts(Plugin plugin, LangManager lang, String footerKey, String cancelKeywordKey,
            String cancelledKey) {
        super(plugin, lang, footerKey, cancelKeywordKey, cancelledKey);
        this.plugin = plugin;
    }

    @Override
    public void prompt(Player player, String question, Consumer<String> callback) {
        super.prompt(player, question, callback);
        InventoryGUI menu = GUIListener.getActiveGUI(player);
        if (menu != null) {
            waiting.put(player.getUniqueId(), menu);
            menu.close();
        }
    }

    // Bukkit no hereda @EventHandler: sin repetirlo aquí, el método sustituido no escucharía nada.
    @Override
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        InventoryGUI menu = waiting.remove(player.getUniqueId());
        super.onChat(event);
        if (menu != null) {
            // Se programa después que la respuesta, así que el menú se abre ya con ella.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    menu.open();
                }
            });
        }
    }

    @Override
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        super.onQuit(event);
        waiting.remove(event.getPlayer().getUniqueId());
    }
}
