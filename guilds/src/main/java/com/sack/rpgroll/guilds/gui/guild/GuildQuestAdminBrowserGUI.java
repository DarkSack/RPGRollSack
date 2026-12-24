package com.sack.rpgroll.guilds.gui.guild;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.guilds.gui.PaginatedGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.guilds.guild.quest.DefinitionFiles;
import com.sack.rpgroll.guilds.guild.quest.GuildQuestDefinition;
import com.sack.rpgroll.guilds.guild.quest.GuildQuestManager;
import com.sack.rpgroll.guilds.guild.quest.GuildQuestType;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

/** Navegador administrativo de definiciones de quest de guild — crear/editar el contenido, no iniciarlas. */
public class GuildQuestAdminBrowserGUI extends PaginatedGUI {

    public static final String BACKGROUND = "quests_admin";
    public static final int SIZE = 45;
    public static final int CONTENT_SLOTS = 36;
    public static final int PREV_SLOT = 36;
    public static final int NEXT_SLOT = 43;
    public static final int NEW_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final GuildQuestManager questManager;
    private final ChatPromptManager chatPromptManager;
    private List<GuildQuestDefinition> definitions = List.of();

    public GuildQuestAdminBrowserGUI(Player player, GuildQuestManager questManager,
            ChatPromptManager chatPromptManager) {
        super(player, GuildMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("guildadmin.quest.browser.title"),
                NamedTextColor.GOLD)), SIZE, CONTENT_SLOTS);
        this.questManager = questManager;
        this.chatPromptManager = chatPromptManager;
    }

    private com.sack.rpgroll.common.lang.LangManager lang() {
        return chatPromptManager.lang();
    }

    @Override
    public void build() {
        definitions = List.copyOf(questManager.getAll()); // al volver del editor o de crear, ya cambió
        super.build();
    }

    @Override
    protected int totalItemCount() {
        return definitions.size();
    }

    @Override
    protected void renderItem(int contentSlot, int absoluteIndex) {

        GuildQuestDefinition definition = definitions.get(absoluteIndex);

        setItem(contentSlot, new ItemBuilder(Material.MAP)
                .setName(ComponentUtils.parse(definition.displayName()))
                .setLore(Component.text(definition.id(), NamedTextColor.DARK_GRAY),
                        ComponentUtils.parseWithDefault(lang().raw("guild.quests.type_target", "type", definition.type(),
                                "target", definition.targetAmount()), NamedTextColor.GRAY),
                        ComponentUtils.parseWithDefault(lang().raw("guildadmin.quest.click_edit"), NamedTextColor.YELLOW))
                .build());
    }

    @Override
    protected void renderExtras() {

        setItem(PREV_SLOT, hasPreviousPage()
                ? GuildMenus.drawn(new ItemBuilder(Material.ARROW)
                        .setName(ComponentUtils.parseWithDefault(lang().raw("common.previous_page"),
                                NamedTextColor.YELLOW)).build(), "previous")
                : GuildMenus.filler());
        setItem(NEXT_SLOT, hasNextPage()
                ? GuildMenus.drawn(new ItemBuilder(Material.ARROW)
                        .setName(ComponentUtils.parseWithDefault(lang().raw("common.next_page"),
                                NamedTextColor.YELLOW)).build(), "next")
                : GuildMenus.filler());
        setItem(NEW_SLOT, GuildMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(ComponentUtils.parseWithDefault(lang().raw("guildadmin.quest.button.new"), NamedTextColor.GREEN))
                .build()));

        setItem(BACK_SLOT, GuildMenus.button(ItemBuilder.createCancelButton(lang().raw("common.close"))));
    }

    @Override
    protected void onItemClick(InventoryClickEvent event, int absoluteIndex) {
        new GuildQuestAdminEditorGUI(player, definitions.get(absoluteIndex), questManager, chatPromptManager,
                this::open).open();
    }

    @Override
    protected void onExtraClick(InventoryClickEvent event) {

        switch (event.getSlot()) {
            case PREV_SLOT -> previousPage();
            case NEXT_SLOT -> nextPage();
            case NEW_SLOT -> promptNew();
            case BACK_SLOT -> close();
            default -> {
            }
        }
    }

    private void promptNew() {
        chatPromptManager.promptKey(player, "guildadmin.quest.prompt_new_id", value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (!DefinitionFiles.isId(id)) {
                lang().send(player, "common.invalid_value", "value", value);
                return;
            }

            if (questManager.exists(id)) {
                lang().send(player, "guildadmin.quest.id_already_exists");
                return;
            }

            GuildQuestDefinition definition = new GuildQuestDefinition(id, id, "", GuildQuestType.GATHER_RESOURCE,
                    null, 1, 0, 0, 1);

            questManager.save(definition);
        });
    }

}
