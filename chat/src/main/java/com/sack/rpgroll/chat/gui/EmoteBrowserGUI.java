package com.sack.rpgroll.chat.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.chat.emote.EmoteDefinition;
import com.sack.rpgroll.chat.emote.EmoteManager;
import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class EmoteBrowserGUI extends PaginatedGUI {

    static final String ID = "emotes";
    static final int SIZE = 45;
    static final int CONTENT_SLOTS = 36;
    static final int PREV_SLOT = 38;
    static final int NEW_SLOT = 40;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;

    private final EmoteManager emoteManager;
    private final ChatPromptManager chatPromptManager;
    private List<EmoteDefinition> emotes = List.of();

    public EmoteBrowserGUI(Player player, EmoteManager emoteManager, ChatPromptManager chatPromptManager) {
        super(player, chatPromptManager.lang(), ChatMenus.title(ID,
                chatPromptManager.lang().component("emote.browser_title")), SIZE, CONTENT_SLOTS,
                PREV_SLOT, NEXT_SLOT);
        this.emoteManager = emoteManager;
        this.chatPromptManager = chatPromptManager;
    }

    @Override
    protected int totalItemCount() {
        return emotes.size();
    }

    @Override
    protected void renderItem(int contentSlot, int absoluteIndex) {

        EmoteDefinition emote = emotes.get(absoluteIndex);
        LangManager lang = chatPromptManager.lang();

        setItem(contentSlot, new ItemBuilder(Material.ARMOR_STAND)
                .setName(Component.text(emote.id(), NamedTextColor.YELLOW))
                .setLore(lang.component("emote.browser_lore_radius", "value",
                                emote.radius() <= 0 ? lang.raw("emote.radius_world") : emote.radius())
                        .colorIfAbsent(NamedTextColor.GRAY),
                        lang.component("gui.click_edit").colorIfAbsent(NamedTextColor.YELLOW))
                .build());
    }

    @Override
    protected void renderExtras() {

        LangManager lang = chatPromptManager.lang();

        setItem(NEW_SLOT, ChatMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("emote.create_new").colorIfAbsent(NamedTextColor.GREEN))
                .build()));

        setItem(BACK_SLOT, ChatMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.close"))));
    }

    @Override
    protected void onItemClick(InventoryClickEvent event, int absoluteIndex) {
        new EmoteEditorGUI(player, emotes.get(absoluteIndex), emoteManager, chatPromptManager, this::open).open();
    }

    @Override
    protected void onExtraClick(InventoryClickEvent event) {

        switch (event.getSlot()) {
            case NEW_SLOT -> promptNew();
            case BACK_SLOT -> close();
            default -> {
            }
        }
    }

    private void promptNew() {
        LangManager lang = chatPromptManager.lang();
        chatPromptManager.prompt(player, lang.raw("emote.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (emoteManager.exists(id)) {
            chatPromptManager.lang().send(player, "emote.already_exists");
            return;
        }

        emoteManager.save(new EmoteDefinition(id, "{player} hace una acción.", "", 0));
    }

    @Override
    protected void refresh() {
        this.emotes = List.copyOf(emoteManager.getAll());
    }

}
