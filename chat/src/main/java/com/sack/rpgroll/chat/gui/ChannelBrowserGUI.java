package com.sack.rpgroll.chat.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.chat.channel.ChannelManager;
import com.sack.rpgroll.chat.channel.ChannelScope;
import com.sack.rpgroll.chat.channel.ChatChannel;
import com.sack.rpgroll.chat.channel.ChatTextFormat;
import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Navegador de canales — click abre el editor completo. */
public class ChannelBrowserGUI extends PaginatedGUI {

    static final String ID = "channels";
    static final int SIZE = 54;
    static final int CONTENT_SLOTS = 45;
    static final int PREV_SLOT = 45;
    static final int NEW_SLOT = 49;
    static final int NEXT_SLOT = 53;

    private final ChannelManager channelManager;
    private final ChatPromptManager chatPromptManager;
    private List<ChatChannel> channels = List.of();

    public ChannelBrowserGUI(Player player, ChannelManager channelManager, ChatPromptManager chatPromptManager) {
        super(player, chatPromptManager.lang(), ChatMenus.title(ID,
                chatPromptManager.lang().component("channel.browser_title")), SIZE, CONTENT_SLOTS,
                PREV_SLOT, NEXT_SLOT);
        this.channelManager = channelManager;
        this.chatPromptManager = chatPromptManager;
    }

    @Override
    protected int totalItemCount() {
        return channels.size();
    }

    @Override
    protected void renderItem(int contentSlot, int absoluteIndex) {

        ChatChannel channel = channels.get(absoluteIndex);

        LangManager lang = chatPromptManager.lang();
        TextColor named = ChatFormats.colorOrNull(channel.color());
        TextColor color = named == null ? NamedTextColor.WHITE : named;

        setItem(contentSlot, new ItemBuilder(ChatMenus.icon(channel.icon()))
                .setName(ComponentUtils.parseWithDefault(channel.displayName(), color))
                .setLore(Component.text(channel.id(), NamedTextColor.DARK_GRAY),
                        lang.component("channel.browser_lore_scope", "scope", channel.scope(), "priority",
                                channel.priority()).colorIfAbsent(NamedTextColor.GRAY),
                        lang.component("gui.click_edit").colorIfAbsent(NamedTextColor.YELLOW))
                .build());
    }

    @Override
    protected void renderExtras() {

        LangManager lang = chatPromptManager.lang();

        setItem(NEW_SLOT, ChatMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("channel.create_new").colorIfAbsent(NamedTextColor.GREEN))
                .build()));
    }

    @Override
    protected void onItemClick(InventoryClickEvent event, int absoluteIndex) {
        new ChannelEditorGUI(player, channels.get(absoluteIndex), channelManager, chatPromptManager, this::open)
                .open();
    }

    @Override
    protected void onExtraClick(InventoryClickEvent event) {

        if (event.getSlot() == NEW_SLOT) {
            promptNew();
        }
    }

    private void promptNew() {
        LangManager lang = chatPromptManager.lang();
        chatPromptManager.prompt(player, lang.raw("channel.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (channelManager.exists(id)) {
            chatPromptManager.lang().send(player, "channel.already_exists");
            return;
        }

        channelManager.save(new ChatChannel(id, id, "PAPER", "WHITE", 0, ChannelScope.GLOBAL, 0, "", "", 0,
                "&7[{channel}] &f{player}&7: &f{message}", ChatTextFormat.LEGACY, "", true, true, false, true, true,
                false));
    }

    @Override
    protected void refresh() {
        this.channels = channelManager.sortedByPriority();
    }

}
