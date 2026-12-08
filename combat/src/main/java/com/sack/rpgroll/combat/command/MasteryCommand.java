package com.sack.rpgroll.combat.command;

import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.mastery.MasteryNode;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.mastery.MasterySettings;
import com.sack.rpgroll.combat.mastery.MasteryTree;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.util.TabCompleteUtil;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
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

    MasteryCommand(Supplier<Collection<Moveset>> families, MasteryService mastery, LangManager lang) {
        this.families = families;
        this.mastery = mastery;
        this.lang = lang;
    }

    void run(CommandSender sender, String[] args) {

        if (!mastery.settings().enabled()) {
            lang.send(sender, "mastery.disabled");
            return;
        }
        if (args.length < 2) {
            if (sender instanceof Player player) {
                overview(player);
            } else {
                lang.send(sender, "general.player_only");
            }
            return;
        }
        Optional<Moveset> family = family(args[1]);
        if (family.isEmpty()) {
            lang.send(sender, "mastery.unknown_family", "id", args[1]);
            return;
        }
        String action = args.length < 3 ? "" : ACTIONS.getOrDefault(args[2].toLowerCase(Locale.ROOT), "?");
        switch (action) {
            case "" -> asPlayer(sender, p -> detail(p, family.get()));
            case "learn" -> asPlayer(sender, p -> learn(p, family.get(), args.length > 3 ? args[3] : ""));
            case "reset" -> asPlayer(sender, p -> reset(p, family.get()));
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

    private void overview(Player player) {
        var profiles = mastery.profiles(player);
        if (profiles.isEmpty()) {
            lang.send(player, "mastery.none");
            return;
        }
        lang.send(player, "mastery.header");
        for (Moveset family : families.get()) {
            if (profiles.containsKey(family.id()) && !profiles.get(family.id()).isEmpty()) {
                lang.send(player, "mastery.line", "family", family.displayName(), "id", family.id(),
                        "level", mastery.level(player, family.id()), "points", mastery.freePoints(player, family.id()));
            }
        }
        lang.send(player, "mastery.hint_family");
    }

    private void detail(Player player, Moveset family) {

        MasterySettings s = mastery.settings();
        String id = family.id();
        int level = mastery.level(player, id);
        double xp = mastery.xp(player, id) - s.curve().total(level);
        lang.send(player, "mastery.detail", "family", family.displayName(), "level", level, "max",
                s.curve().maxLevel(), "xp", Math.round(xp), "next", Math.round(s.curve().toNext(level)),
                "points", mastery.freePoints(player, id));
        lang.send(player, "mastery.bonuses", "damage", percent(mastery.bonus(player, id, Bonus.DAMAGE)),
                "stamina", percent(mastery.bonus(player, id, Bonus.STAMINA)),
                "guard", percent(mastery.bonus(player, id, Bonus.GUARD)),
                "parry", Math.round(mastery.bonus(player, id, Bonus.PARRY)),
                "dodge", percent(mastery.bonus(player, id, Bonus.DODGE)),
                "technique", percent(mastery.bonus(player, id, Bonus.TECHNIQUE)));
        Map<String, Integer> ranks = mastery.profiles(player).get(id) == null ? Map.of()
                : mastery.profiles(player).get(id).ranks();
        String branch = null;
        for (MasteryNode node : s.tree().nodes()) {
            if (!node.branch().equals(branch)) {
                branch = node.branch();
                lang.send(player, "mastery.branch", "branch", lang.raw("mastery.branch_name." + branch));
            }
            int rank = ranks.getOrDefault(node.id(), 0);
            MasteryTree.Check check = s.tree().check(ranks, node.id(), mastery.freePoints(player, id));
            String state = rank >= node.maxRank() ? "max" : check == MasteryTree.Check.OK ? "open" : "locked";
            lang.send(player, "mastery.node", "state", lang.raw("mastery.state." + state), "name", name(node),
                    "rank", rank, "max", node.maxRank(), "bonus", bonusText(node), "id", node.id(),
                    "cost", node.cost());
        }
        lang.send(player, "mastery.hint", "family", id);
    }

    private String name(MasteryNode node) {
        String key = "mastery.node_name." + node.id();
        String name = lang.raw(key);
        return name == null || name.equals(key) ? node.id() : name;
    }

    private String bonusText(MasteryNode node) {
        List<String> parts = new ArrayList<>();
        node.perRank().forEach((bonus, value) -> parts.add(lang.raw("mastery.bonus." + bonus.name().toLowerCase(
                Locale.ROOT), "value", bonus == Bonus.PARRY ? String.valueOf(Math.round(value)) : percent(value))));
        return String.join(", ", parts);
    }

    private static String percent(double fraction) {
        double p = Math.round(fraction * 1000) / 10.0;
        return p == Math.rint(p) ? String.valueOf((long) p) : String.valueOf(p);
    }

    private void learn(Player player, Moveset family, String node) {
        MasteryTree.Check check = mastery.learn(player, family.id(), node.toLowerCase(Locale.ROOT));
        if (check == MasteryTree.Check.OK) {
            MasteryNode def = mastery.settings().tree().get(node.toLowerCase(Locale.ROOT));
            lang.send(player, "mastery.learned", "name", name(def), "rank",
                    mastery.profiles(player).get(family.id()).ranks().get(def.id()), "points",
                    mastery.freePoints(player, family.id()));
        } else {
            lang.send(player, "mastery.check." + check.name().toLowerCase(Locale.ROOT), "id", node);
        }
    }

    private void reset(Player player, Moveset family) {
        switch (mastery.reset(player, family.id(), false)) {
            case OK -> lang.send(player, "mastery.reset_done", "family", family.displayName(),
                    "points", mastery.freePoints(player, family.id()));
            case DISABLED -> lang.send(player, "mastery.reset_disabled");
            case NOTHING -> lang.send(player, "mastery.reset_nothing");
            case COOLDOWN -> lang.send(player, "mastery.reset_cooldown", "hours",
                    Math.ceil(mastery.resetWait(player, family.id()) / 360_000.0) / 10);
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
