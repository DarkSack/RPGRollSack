package com.sack.rpgroll.combat.command;

import com.sack.rpgroll.combat.gui.Menus;
import com.sack.rpgroll.combat.mastery.MasteryNode;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.mastery.MasteryTree;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.util.TabCompleteUtil;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * {@code /rpgcombat mastery [familia] [learn <nodo> | reset | set <nivel> [jugador] | xp <cantidad> [jugador]]}.
 * Las acciones aceptan también su palabra en español y en portugués.
 */
final class MasteryCommand {

    static final String ADMIN = "rpgcombat.admin.mastery";
    private static final Map<String, String> ACTIONS = Map.of("learn", "learn", "aprender", "learn",
            "reset", "reset", "reiniciar", "reset", "set", "set", "poner", "set", "definir", "set", "xp", "xp",
            "exp", "xp");

    private final Supplier<Collection<Moveset>> families;
    private final MasteryService mastery;
    private final LangManager lang;
    private final Menus menus;

    MasteryCommand(Supplier<Collection<Moveset>> families, MasteryService mastery, LangManager lang, Menus menus) {
        this.families = families;
        this.mastery = mastery;
        this.lang = lang;
        this.menus = menus;
    }

    void run(CommandSender sender, String[] args) {

        if (!mastery.settings().enabled()) {
            lang.send(sender, "mastery.disabled");
            return;
        }
        if (args.length < 2) {
            asPlayer(sender, menus::families);
            return;
        }
        Optional<Moveset> family = family(args[1]);
        if (family.isEmpty()) {
            lang.send(sender, "mastery.unknown_family", "id", args[1]);
            return;
        }
        String action = args.length < 3 ? "" : ACTIONS.getOrDefault(args[2].toLowerCase(Locale.ROOT), "?");
        switch (action) {
            case "" -> asPlayer(sender, p -> menus.tree(p, family.get().id()));
            case "learn" -> asPlayer(sender, p -> learn(p, family.get(), args.length > 3 ? args[3] : ""));
            case "reset" -> asPlayer(sender, p -> menus.text().reset(mastery, p, family.get().id(),
                    family.get().displayName()));
            case "set", "xp" -> admin(sender, family.get(), action, args);
            default -> lang.send(sender, "mastery.usage");
        }
    }

    private void asPlayer(CommandSender sender, java.util.function.Consumer<Player> action) {
        if (sender instanceof Player player) {
            action.accept(player);
        } else {
            lang.send(sender, "general.player_only");
        }
    }

    private Optional<Moveset> family(String id) {
        return families.get().stream().filter(f -> f.id().equalsIgnoreCase(id)).findFirst();
    }

    private void learn(Player player, Moveset family, String node) {
        MasteryTree.Check check = mastery.learn(player, family.id(), node.toLowerCase(Locale.ROOT));
        if (check == MasteryTree.Check.OK) {
            MasteryNode def = mastery.settings().tree().get(node.toLowerCase(Locale.ROOT));
            lang.send(player, "mastery.learned", "name", menus.text().named("mastery.node_name", def.id()), "rank",
                    mastery.profiles(player).get(family.id()).ranks().get(def.id()), "points",
                    mastery.freePoints(player, family.id()));
        } else {
            player.sendMessage(ComponentUtils.parse(menus.text().check(check, node)));
        }
    }

    private void admin(CommandSender sender, Moveset family, String action, String[] args) {

        if (!sender.hasPermission(ADMIN)) {
            lang.send(sender, "general.no_permission");
            return;
        }
        Player target = args.length > 4 ? Bukkit.getPlayerExact(args[4])
                : sender instanceof Player p ? p : null;
        if (target == null) {
            lang.send(sender, "give.unknown_player", "player", args.length > 4 ? args[4] : "?");
            return;
        }
        double value;
        try {
            value = Double.parseDouble(args.length > 3 ? args[3] : "");
        } catch (NumberFormatException e) {
            lang.send(sender, "mastery.usage");
            return;
        }
        if (action.equals("set")) {
            mastery.setLevel(target, family.id(), (int) value);
            lang.send(sender, "mastery.set", "player", target.getName(), "family", family.displayName(),
                    "level", mastery.level(target, family.id()));
        } else {
            mastery.gain(target, family.id(), Math.max(0, value));
            lang.send(sender, "mastery.xp_given", "player", target.getName(), "family", family.displayName(),
                    "xp", value);
        }
    }

    List<String> complete(CommandSender sender, String[] args) {
        String last = args[args.length - 1];
        return switch (args.length) {
            case 2 -> TabCompleteUtil.filter(last, families.get().stream().map(Moveset::id).toList());
            case 3 -> TabCompleteUtil.filter(last, sender.hasPermission(ADMIN)
                    ? List.of("learn", "reset", "set", "xp") : List.of("learn", "reset"));
            case 4 -> args[2].equalsIgnoreCase("learn") ? TabCompleteUtil.filter(last,
                    mastery.settings().tree().nodes().stream().map(MasteryNode::id).toList()) : List.of();
            case 5 -> sender.hasPermission(ADMIN) ? TabCompleteUtil.onlinePlayerNames(last) : List.of();
            default -> List.of();
        };
    }
}
