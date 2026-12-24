package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.SocketDefinition;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;


/** Editor de ranuras de socket (para insertar gemas en tiempo de juego). */
public class SocketsEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "engarces";
    public static final int SIZE = 45;
    public static final int ADD_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public SocketsEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.sockets.title",
                "id", session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        for (int slot = 36; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.control());
        }

        for (int i = 0; i < session.sockets.size() && i < 36; i++) {

            SocketDefinition socket = session.sockets.get(i);

            setItem(i, new ItemBuilder(Material.AMETHYST_SHARD)
                    .setName(Component.text(socket.id(), NamedTextColor.AQUA))
                    .setLore(lang.component("editor.sockets.accepted_types",
                                    "types", socket.acceptedTypes().isEmpty()
                                            ? lang.raw("editor.sockets.any_type")
                                            : String.join(", ", socket.acceptedTypes())),
                            lang.component("editor.common.shift_click_remove"))
                    .build());
        }

        setItem(ADD_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.sockets.add"))
                .build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < session.sockets.size() && slot < 36) {
            if (event.isShiftClick()) {
                session.sockets.remove(slot);
                build();
            }
            return;
        }

        if (slot == ADD_SLOT) {
            promptAdd();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptAdd() {
        session.chatPromptManager.prompt(player, lang.raw("editor.sockets.prompt_add"),
                value -> ChatFormats.read(player, lang, value, line -> {
                    SocketDefinition socket = ChatFormats.socket(line);
                    // La gema puesta se guarda por el id del socket: dos iguales compartirían la misma.
                    if (session.sockets.stream().anyMatch(other -> other.id().equals(socket.id()))) {
                        throw new IllegalArgumentException(socket.id());
                    }
                    return socket;
                }, session.sockets::add));
    }

}
