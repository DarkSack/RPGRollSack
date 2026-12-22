package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.command.Senders;
import com.sack.rpgroll.util.TabCompleteUtil;
import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /altares para los jugadores y /mobadmin encounter para los administradores. */
public final class AltarsCommand implements CommandExecutor {

    private static final List<String> ADMIN = List.of("list", "start", "stop");

    private final EncounterService service;
    private final EncounterManager altars;
    private final Offerings offerings;
    private final LangManager lang;

    public AltarsCommand(EncounterService service, EncounterManager altars, Offerings offerings, LangManager lang) {
        this.service = service;
        this.altars = altars;
        this.offerings = offerings;
        this.lang = lang;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "boss.admin.player_only");
        } else if (!service.enabled() || altars.getAll().isEmpty()) {
            lang.send(player, "boss.menu.off");
        } else {
            new AltarsGUI(player, service, altars, offerings, lang).open();
        }
        return true;
    }

    /** {@code /mobadmin encounter list | start <id> | stop}. */
    public void admin(CommandSender sender, String[] args) {

        switch (args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> list(sender);
            case "stop" -> {
                lang.send(sender, "boss.admin.stopped", "count", service.active().size());
                service.stopAll();
            }
            case "start" -> start(sender, args.length < 3 ? null : args[2]);
            default -> lang.send(sender, "boss.admin.usage");
        }
    }

    private void list(CommandSender sender) {
        lang.send(sender, "boss.admin.list", "count", service.active().size());
        for (Encounter fight : service.active()) {
            Location at = fight.center();
            lang.send(sender, "boss.admin.entry", "boss", service.name(fight.definition()), "players",
                    service.participants(fight).size(), "world", at.getWorld().getName(), "x", at.getBlockX(), "y",
                    at.getBlockY(), "z", at.getBlockZ());
        }
    }

    private void start(CommandSender sender, String id) {
        EncounterDefinition altar = id == null ? null : altars.get(id).orElse(null);
        if (altar == null) {
            lang.send(sender, id == null ? "boss.admin.usage" : "boss.admin.unknown", "id", id);
        } else if (Senders.asPlayer(sender) instanceof Player player) {
            service.startHere(altar, player.getLocation());
        } else {
            lang.send(sender, "boss.admin.player_only");
        }
    }

    public List<String> tabComplete(String[] args) {
        if (args.length == 2) {
            return TabCompleteUtil.filter(args[1], ADMIN);
        }
        return args.length == 3 && args[1].equalsIgnoreCase("start")
                ? TabCompleteUtil.filter(args[2], altars.getAll().stream().map(EncounterDefinition::id).toList())
                : List.of();
    }

}
