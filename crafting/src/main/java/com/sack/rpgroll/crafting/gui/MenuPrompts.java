package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Preguntas por chat desde un menú: lo cierra para poder escribir y lo vuelve a abrir con la respuesta, también al
 * cancelar, salvo que la respuesta abra otro. Quien responde no tiene que reabrirlo. Como el de RPGRoll-Chat, encadena:
 * si la respuesta hace otra pregunta, el menú espera también a esa.
 */
public class MenuPrompts extends ChatPromptManager {

    private final Plugin plugin;
    // Se escribe en el hilo principal y se lee en el del chat (asíncrono).
    private final Map<UUID, InventoryGUI> waiting = new ConcurrentHashMap<>();
    private final Set<UUID> asked = ConcurrentHashMap.newKeySet(); // con una pregunta sin responder

    public MenuPrompts(Plugin plugin, LangManager lang) {
        super(plugin, lang, "chat_prompt.footer", "chat_prompt.cancel_keyword", "chat_prompt.cancelled");
        this.plugin = plugin;
    }

    /** Pregunta por chat y pasa a {@code action} lo que entienda {@code parser}. */
    static <T> void ask(ChatPromptManager prompts, Player player, String key, Function<String, T> parser,
            Consumer<T> action) {
        prompts.promptKey(player, key, line -> ChatFormats.read(player, prompts.lang(), line, parser, action));
    }

    /** Lo mismo en un campo que puede quedar vacío: el clic derecho responde "" sin preguntar. */
    static <T> void askOrClear(InventoryClickEvent event, ChatPromptManager prompts, String key,
            Function<String, T> parser, Consumer<T> action) {
        Player player = (Player) event.getWhoClicked();
        if (event.isRightClick()) {
            ChatFormats.read(player, prompts.lang(), "", parser, action);
        } else {
            ask(prompts, player, key, parser, action);
        }
    }

    @Override
    public void prompt(Player player, String question, Consumer<String> callback) {
        super.prompt(player, question, callback);
        closeMenu(player);
    }

    @Override
    public void promptKey(Player player, String questionKey, Consumer<String> callback, Object... placeholderPairs) {
        super.promptKey(player, questionKey, callback, placeholderPairs);
        closeMenu(player);
    }

    private void closeMenu(Player player) {
        asked.add(player.getUniqueId());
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
        UUID uuid = player.getUniqueId();
        InventoryGUI menu = waiting.remove(uuid);
        asked.remove(uuid);
        super.onChat(event);
        if (menu != null) {
            // Se programa después que la respuesta, así que el menú se abre ya con ella.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (asked.contains(uuid)) {
                    waiting.put(uuid, menu);
                    return;
                }
                InventoryGUI now = GUIListener.getActiveGUI(player);
                if (player.isOnline() && (now == null || now == menu)) { // si no, la respuesta abrió otro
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
        asked.remove(event.getPlayer().getUniqueId());
    }
}
