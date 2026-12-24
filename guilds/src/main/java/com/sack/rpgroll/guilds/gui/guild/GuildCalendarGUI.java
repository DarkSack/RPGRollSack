package com.sack.rpgroll.guilds.gui.guild;

import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.guilds.guild.Guild;
import com.sack.rpgroll.guilds.guild.GuildManager;
import com.sack.rpgroll.guilds.guild.event.GuildEvent;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class GuildCalendarGUI extends InventoryGUI {

    public static final String BACKGROUND = "gremio_calendario";

    public static final int SIZE = 45;
    private static final long MAX_MINUTES = 366L * 24 * 60;
    public static final int ADD_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final Guild guild;
    private final GuildManager guildManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<GuildEvent> events = List.of();

    public GuildCalendarGUI(Player player, Guild guild, GuildManager guildManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, GuildMenus.title(BACKGROUND, chatPromptManager.lang().component("guild.calendar.title", "name",
                guild.name())), SIZE);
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

        events = guild.calendar();

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, GuildMenus.filler());
        }

        SimpleDateFormat format = new SimpleDateFormat("dd/MM HH:mm");

        for (int i = 0; i < events.size() && i < 36; i++) {

            GuildEvent event = events.get(i);

            setItem(i, new ItemBuilder(Material.CLOCK)
                    .setName(ComponentUtils.parse(event.name()))
                    .setLore(Component.text(event.type() + " · " + format.format(new Date(event.scheduledAtMillis())),
                            NamedTextColor.GRAY),
                            Component.text(event.description(), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(lang().raw("guild.calendar.lore.shift_click_delete"), NamedTextColor.DARK_GRAY))
                    .build());
        }

        setItem(ADD_SLOT, GuildMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(ComponentUtils.parseWithDefault(lang().raw("guild.calendar.button.add"), NamedTextColor.GREEN))
                .build()));

        setItem(BACK_SLOT, GuildMenus.button(ItemBuilder.createCancelButton(lang().raw("common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        if (GuildMenus.leftGuild(player, guild)) {
            return;
        }

        int slot = event.getSlot();

        boolean canManage = guild.roleOf(player.getUniqueId()).canManageSettings();

        if (slot < events.size() && slot < 36) {

            if (event.isShiftClick()) {

                if (!canManage) {
                    lang().send(player, "guild.calendar.no_permission_edit");
                    return;
                }

                guild.removeCalendarEvent(events.get(slot).id());
                guildManager.save(guild);
                build();
            }
            return;
        }

        if (slot == ADD_SLOT) {

            if (!canManage) {
                lang().send(player, "guild.calendar.no_permission_add");
                return;
            }

            promptNewEvent();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNewEvent() {
        chatPromptManager.promptKey(player, "guild.calendar.prompt_new_event", value -> {

                    if (!GuildMenus.canManage(player, guild)) {
                        return;
                    }

                    String[] parts = value.split(";", 4);

                    if (parts.length < 4) {
                        lang().send(player, "guild.calendar.invalid_format");
                        return;
                    }

                    long minutes;
                    try {
                        minutes = Long.parseLong(parts[2].trim());
                        if (minutes < 1 || minutes > MAX_MINUTES) {
                            throw new NumberFormatException(parts[2]); // con uno enorme, la fecha se desbordaba
                        }
                    } catch (NumberFormatException e) {
                        lang().send(player, "guild.calendar.minutes_not_a_number");
                        return;
                    }

                    GuildEvent guildEvent = new GuildEvent(UUID.randomUUID().toString(), parts[0].trim(),
                            parts[1].trim(), parts[3].trim(),
                            System.currentTimeMillis() + minutes * 60_000);

                    guild.addCalendarEvent(guildEvent);
                    guildManager.save(guild);
                });
    }

}
