package com.sack.rpgroll.guilds.gui.guild;

import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.guilds.gui.MenuPrompts;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.guilds.guild.Guild;
import com.sack.rpgroll.guilds.guild.GuildManager;
import com.sack.rpgroll.util.PlayerText;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

public class GuildCustomizationGUI extends InventoryGUI {

    public static final String BACKGROUND = "gremio_personalizar";

    public static final int SIZE = 27;
    public static final int COLOR_SLOT = 10;
    public static final int ICON_SLOT = 11;
    public static final int MOTTO_SLOT = 12;
    public static final int DESCRIPTION_SLOT = 13;
    public static final int NAME_SLOT = 14;
    public static final int BACK_SLOT = 26;

    private static final NamedTextColor[] PALETTE = { NamedTextColor.GOLD, NamedTextColor.RED, NamedTextColor.GREEN,
            NamedTextColor.AQUA, NamedTextColor.LIGHT_PURPLE, NamedTextColor.BLUE, NamedTextColor.WHITE };

    private final Guild guild;
    private final GuildManager guildManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;

    public GuildCustomizationGUI(Player player, Guild guild, GuildManager guildManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, GuildMenus.title(BACKGROUND, chatPromptManager.lang().component("guild.customization.title",
                "name", guild.name())), SIZE);
        this.guild = guild;
        this.guildManager = guildManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private com.sack.rpgroll.common.lang.LangManager lang() {
        return chatPromptManager.lang();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, GuildMenus.filler());
        }

        setItem(NAME_SLOT, GuildMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang().component("guild.customization.name_label", "name", guild.name()))
                .build()));

        setItem(COLOR_SLOT, GuildMenus.button(new ItemBuilder(Material.WHITE_DYE)
                .setName(ComponentUtils.parseWithDefault(lang().raw("guild.customization.color_label", "color", guild.color()),
                        guild.color()))
                .setLore(ComponentUtils.parseWithDefault(lang().raw("guild.customization.lore.click_to_change"), NamedTextColor.GRAY))
                .build()));

        setItem(ICON_SLOT, new ItemBuilder(guild.icon())
                .setName(ComponentUtils.parseWithDefault(lang().raw("guild.customization.icon_label", "icon", guild.icon()), NamedTextColor.YELLOW))
                .setLore(ComponentUtils.parseWithDefault(lang().raw("guild.customization.lore.click_to_type_material"), NamedTextColor.GRAY))
                .build());

        setItem(MOTTO_SLOT, GuildMenus.button(new ItemBuilder(Material.BOOK)
                .setName(ComponentUtils.parseWithDefault(lang().raw("guild.customization.motto_label", "motto",
                        guild.motto().isBlank() ? lang().raw("guild.customization.no_motto") : guild.motto()), NamedTextColor.YELLOW))
                .setLore(lang().component("common.clear_hint"))
                .build()));

        setItem(DESCRIPTION_SLOT, GuildMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(ComponentUtils.parseWithDefault(lang().raw("guild.customization.description_label"), NamedTextColor.YELLOW))
                .setLore(GuildMenus.clearable(lang(), guild.description().isBlank()
                        ? lang().raw("guild.customization.no_description") : guild.description()))
                .build()));

        setItem(BACK_SLOT, GuildMenus.button(ItemBuilder.createCancelButton(lang().raw("common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        if (GuildMenus.leftGuild(player, guild)) {
            return;
        }

        if (!guild.roleOf(player.getUniqueId()).canManageSettings() && event.getSlot() != BACK_SLOT) {
            lang().send(player, "guild.customization.no_permission");
            return;
        }

        switch (event.getSlot()) {
            case NAME_SLOT -> chatPromptManager.promptKey(player, "guild.customization.prompt_name", value -> {
                String name = PlayerText.clean(value);
                if (name.isBlank() || name.length() > 24) { // el mismo tope que al fundarlo
                    lang().send(player, "guild.create.invalid_name");
                    return;
                }
                change(() -> guild.setName(name));
            });
            case COLOR_SLOT -> {
                int currentIndex = java.util.Arrays.asList(PALETTE).indexOf(guild.color());
                guild.setColor(PALETTE[(Math.max(0, currentIndex) + 1) % PALETTE.length]);
                guildManager.save(guild);
                build();
            }
            case ICON_SLOT -> chatPromptManager.promptKey(player, "guild.customization.prompt_icon", value -> {
                Material icon = Material.matchMaterial(value.trim());
                if (icon == null || !icon.isItem() || icon.isAir()) {
                    lang().send(player, "guild.customization.invalid_material");
                    return;
                }
                change(() -> guild.setIcon(icon));
            });
            case MOTTO_SLOT -> MenuPrompts.askOrClear(event, chatPromptManager, "guild.customization.prompt_motto",
                    value -> change(() -> guild.setMotto(value.trim())));
            case DESCRIPTION_SLOT -> MenuPrompts.askOrClear(event, chatPromptManager,
                    "guild.customization.prompt_description",
                            value -> change(() -> guild.setDescription(value.trim())));
            case BACK_SLOT -> onBack.run();
            default -> {
            }
        }
    }

    /** Clic derecho responde en el acto; lo escrito, cuando llega: entonces ya pudo dejar de ser el líder. */
    private void change(Runnable edit) {
        if (GuildMenus.canManage(player, guild)) {
            edit.run();
            guildManager.save(guild);
            build();
        }
    }

}
