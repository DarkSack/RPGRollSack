package com.sack.rpgroll.guilds.gui.guild;

import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.guilds.guild.Guild;
import com.sack.rpgroll.guilds.guild.GuildManager;
import com.sack.rpgroll.guilds.guild.GuildRole;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.UUID;

public class GuildMembersGUI extends InventoryGUI {

    public static final String BACKGROUND = "gremio_miembros";

    public static final int SIZE = 54;
    public static final int INVITE_SLOT = 49;
    public static final int BACK_SLOT = 53;

    private final Guild guild;
    private final GuildManager guildManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<UUID> memberOrder = List.of();

    public GuildMembersGUI(Player player, Guild guild, GuildManager guildManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, GuildMenus.title(BACKGROUND, chatPromptManager.lang().component("guild.members.title", "name",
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

        memberOrder = List.copyOf(guild.members().keySet());

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, GuildMenus.filler());
        }

        for (int i = 0; i < memberOrder.size() && i < 45; i++) {

            UUID memberId = memberOrder.get(i);
            var offline = Bukkit.getOfflinePlayer(memberId);
            GuildRole role = guild.roleOf(memberId);

            setItem(i, ItemBuilder.skull(null)
                    .setName(Component.text((offline.getName() != null ? offline.getName() : memberId.toString())
                            + " — " + role, role == GuildRole.LEADER ? NamedTextColor.GOLD : NamedTextColor.YELLOW))
                    .setLore(ComponentUtils.parseWithDefault(lang().raw("guild.members.lore.next_role"), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(lang().raw("guild.members.lore.kick"), NamedTextColor.GRAY))
                    .build());
        }

        setItem(INVITE_SLOT, GuildMenus.button(new ItemBuilder(org.bukkit.Material.PLAYER_HEAD)
                .setName(ComponentUtils.parseWithDefault(lang().raw("guild.members.button.invite"), NamedTextColor.GREEN))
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
        GuildRole myRole = guild.roleOf(player.getUniqueId());

        if (slot < memberOrder.size() && slot < 45) {

            UUID targetId = memberOrder.get(slot);

            if (targetId.equals(player.getUniqueId())) {
                return;
            }

            GuildRole targetRole = guild.roleOf(targetId);

            if (event.isShiftClick()) {
                if (!myRole.canKick() || !myRole.outranks(targetRole)) {
                    lang().send(player, "guild.members.no_permission_kick");
                    return;
                }
                guild.removeMember(targetId);
                guildManager.save(guild);
                build();
                return;
            }

            if (!myRole.canManageSettings() && myRole != GuildRole.LEADER) {
                lang().send(player, "guild.members.no_permission_role");
                return;
            }

            if (targetRole == GuildRole.LEADER) {
                return;
            }

            GuildRole[] values = { GuildRole.OFFICER, GuildRole.MEMBER, GuildRole.RECRUIT };
            int currentIndex = java.util.Arrays.asList(values).indexOf(targetRole);
            GuildRole next = values[(Math.max(0, currentIndex) + 1) % values.length];

            guild.setRole(targetId, next);
            guildManager.save(guild);
            build();
            return;
        }

        if (slot == INVITE_SLOT) {

            if (!myRole.canInvite()) {
                lang().send(player, "guild.members.no_permission_invite");
                return;
            }

            chatPromptManager.promptKey(player, "guild.members.prompt_invite", value -> {

                if (!GuildMenus.isMember(player, guild) || !guild.roleOf(player.getUniqueId()).canInvite()) {
                    lang().send(player, "guild.members.no_permission_invite");
                    return;
                }

                Player target = Bukkit.getPlayerExact(value.trim());
                if (target == null) {
                    lang().send(player, "common.player_not_found");
                    return;
                }
                if (guildManager.findByMember(target.getUniqueId()).isPresent()) {
                    lang().send(player, "guild.members.target_already_in_guild");
                    return;
                }
                guildManager.invite(player.getUniqueId(), guild.id(), target.getUniqueId());
                lang().send(target, "guild.members.invite_received", "player", player.getName(),
                        "guild", guild.name(), "id", guild.id());
                lang().send(player, "guild.members.invite_sent");
            });
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
