package com.sack.rpgroll.chat.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.chat.role.ChatRole;
import com.sack.rpgroll.chat.role.ChatRoleManager;
import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class ChatRoleBrowserGUI extends PaginatedGUI {

    static final String ID = "roles";
    static final int SIZE = 45;
    static final int CONTENT_SLOTS = 36;
    static final int PREV_SLOT = 38;
    static final int NEW_SLOT = 40;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;

    private final ChatRoleManager roleManager;
    private final ChatPromptManager chatPromptManager;
    private List<ChatRole> roles = List.of();

    public ChatRoleBrowserGUI(Player player, ChatRoleManager roleManager, ChatPromptManager chatPromptManager) {
        super(player, chatPromptManager.lang(), ChatMenus.title(ID,
                chatPromptManager.lang().component("role.browser_title")), SIZE, CONTENT_SLOTS,
                PREV_SLOT, NEXT_SLOT);
        this.roleManager = roleManager;
        this.chatPromptManager = chatPromptManager;
    }

    @Override
    protected int totalItemCount() {
        return roles.size();
    }

    @Override
    protected void renderItem(int contentSlot, int absoluteIndex) {

        ChatRole role = roles.get(absoluteIndex);
        LangManager lang = chatPromptManager.lang();

        setItem(contentSlot, new ItemBuilder(Material.NAME_TAG)
                .setName(Component.text(role.id(), NamedTextColor.YELLOW))
                .setLore(lang.component("role.browser_lore_priority", "priority", role.priority())
                                .colorIfAbsent(NamedTextColor.GRAY),
                        lang.component("role.browser_lore_permission", "value",
                                role.permission() == null || role.permission().isBlank()
                                        ? lang.raw("gui.none") : role.permission())
                                .colorIfAbsent(NamedTextColor.GRAY),
                        lang.component("gui.click_edit").colorIfAbsent(NamedTextColor.YELLOW))
                .build());
    }

    @Override
    protected void renderExtras() {

        LangManager lang = chatPromptManager.lang();

        setItem(NEW_SLOT, ChatMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("role.create_new").colorIfAbsent(NamedTextColor.GREEN))
                .build()));

        setItem(BACK_SLOT, ChatMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.close"))));
    }

    @Override
    protected void onItemClick(InventoryClickEvent event, int absoluteIndex) {
        new ChatRoleEditorGUI(player, roles.get(absoluteIndex), roleManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("role.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (roleManager.exists(id)) {
            chatPromptManager.lang().send(player, "role.already_exists");
            return;
        }

        roleManager.save(new ChatRole(id, "", "", "WHITE", "", 0, ""));
    }

    @Override
    protected void refresh() {
        this.roles = List.copyOf(roleManager.getAll());
    }

}
