package com.sack.rpgroll.combat.command;

import com.sack.rpgroll.combat.engine.CombatEngine;
import com.sack.rpgroll.combat.gui.CombatText;
import com.sack.rpgroll.combat.gui.Menus;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.weapon.Weapon;
import com.sack.rpgroll.combat.weapon.WeaponCatalog;
import com.sack.rpgroll.combat.weapon.WeaponItems;
import com.sack.rpgroll.combat.weapon.WeaponResolver;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.util.TabCompleteUtil;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** {@code /rpgcombat}: abre los menús al jugador y lleva las herramientas de administración. */
public final class CombatCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER = List.of("weapons", "controls", "mastery");
    private static final List<String> ADMIN = List.of("give", "inspect", "debug", "reload");
    private static final int MAX_AMOUNT = 64;

    private final Supplier<Collection<Moveset>> families;
    private final WeaponCatalog catalog;
    private final WeaponResolver resolver;
    private final WeaponItems items;
    private final CombatEngine engine;
    private final LangManager lang;
    private final Menus menus;
    private final Runnable reload;
    private final MasteryCommand mastery;

    public CombatCommand(Supplier<Collection<Moveset>> families, WeaponCatalog catalog, WeaponResolver resolver,
                         WeaponItems items, CombatEngine engine, LangManager lang, Menus menus, Runnable reload) {
        this.families = families;
        this.catalog = catalog;
        this.resolver = resolver;
        this.items = items;
        this.engine = engine;
        this.lang = lang;
        this.menus = menus;
        this.reload = reload;
        this.mastery = new MasteryCommand(families, engine.mastery(), lang, menus);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub) && !sender.hasPermission("rpgcombat.admin." + sub)) {
            lang.send(sender, "general.no_permission");
            return true;
        }
        switch (sub) {
            case "weapons" -> weapons(sender, args);
            case "controls" -> controls(sender);
            case "mastery" -> mastery.run(sender, args);
            case "give" -> give(sender, args);
            case "inspect" -> asPlayer(sender, this::inspect);
            case "debug" -> asPlayer(sender, p -> lang.send(p, engine.toggleDebug(p) ? "debug.on" : "debug.off"));
            case "reload" -> {
                reload.run();
                lang.send(sender, "general.reloaded", "families", families.get().size(),
                        "weapons", catalog.all().size());
            }
            case "" -> {
                if (sender instanceof Player player) {
                    menus.hub(player);
                } else {
                    usage(sender);
                }
            }
            default -> usage(sender);
        }
        return true;
    }

    private void usage(CommandSender sender) {
        lang.send(sender, "usage.player");
        if (ADMIN.stream().anyMatch(a -> sender.hasPermission("rpgcombat.admin." + a))) {
            lang.send(sender, "usage.admin");
        }
    }

    /** El menú al jugador; la consola, por escrito. */
    private void controls(CommandSender sender) {
        if (sender instanceof Player player) {
            menus.controls(player);
            return;
        }
        for (CombatText.Move move : CombatText.Move.values()) {
            lang.send(sender, "general.control", "name", menus.text().name(move), "how", menus.text().how(move),
                    "what", menus.text().what(move));
        }
    }

    private void asPlayer(CommandSender sender, Consumer<Player> action) {
        if (sender instanceof Player player) {
            action.accept(player);
        } else {
            lang.send(sender, "general.player_only");
        }
    }

    /** El menú al jugador; la consola, por escrito. */
    private void weapons(CommandSender sender, String[] args) {

        if (args.length < 2) {
            if (sender instanceof Player player) {
                menus.families(player);
                return;
            }
            lang.send(sender, "weapons.header");
            families.get().forEach(f -> lang.send(sender, "weapons.family", "name", f.displayName(), "id", f.id()));
            lang.send(sender, "weapons.hint");
            return;
        }
        Optional<Moveset> family = families.get().stream().filter(f -> f.id().equalsIgnoreCase(args[1])).findFirst();
        if (family.isEmpty()) {
            lang.send(sender, "weapons.unknown_family", "id", args[1]);
            return;
        }
        if (sender instanceof Player player) {
            menus.family(player, family.get().id());
            return;
        }
        describe(sender, family.get());
        for (Weapon weapon : catalog.all()) {
            if (weapon.family().id().equals(family.get().id())) {
                lang.send(sender, "weapons.weapon", "name", weapon.def().displayName(), "id", weapon.def().id());
            }
        }
    }

    private void describe(CommandSender sender, Moveset family) {
        lang.send(sender, family.twoHanded() ? "family.title_two_handed" : "family.title", "name",
                family.displayName());
        if (!family.light().isEmpty()) {
            combo(sender, "family.combo", family.light());
        }
        if (family.ranged() != null) {
            sender.sendMessage(ComponentUtils.parse(menus.text().ranged(family.ranged())));
        }
        if (!family.dual().isEmpty()) {
            combo(sender, "family.dual", family.dual());
        }
        for (AttackKind kind : AttackKind.values()) {
            AttackDef attack = family.special().get(kind);
            if (attack != null) {
                lang.send(sender, "family.special", "kind", kind, "attack", menus.text().attack(attack));
            }
        }
        if (family.guard() != null) {
            sender.sendMessage(ComponentUtils.parse(menus.text().guard(family.guard())));
        }
    }

    private void combo(CommandSender sender, String key, List<AttackDef> attacks) {
        lang.send(sender, key, "attacks", String.join(lang.raw("family.separator"),
                attacks.stream().map(menus.text()::attack).toList()));
    }

    private void give(CommandSender sender, String[] args) {

        if (args.length < 3) {
            lang.send(sender, "give.usage");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            lang.send(sender, "give.unknown_player", "player", args[1]);
            return;
        }
        Optional<Weapon> weapon = catalog.get(args[2].toLowerCase(Locale.ROOT)).filter(w -> w.def().item() != null);
        if (weapon.isEmpty()) {
            lang.send(sender, "give.unknown_weapon", "id", args[2]);
            return;
        }
        int amount;
        try {
            amount = args.length > 3 ? Math.clamp(Integer.parseInt(args[3]), 1, MAX_AMOUNT) : 1;
        } catch (NumberFormatException e) {
            lang.send(sender, "give.usage");
            return;
        }
        items.give(target, weapon.get(), amount);
        lang.send(sender, "give.done", "amount", amount, "weapon", weapon.get().def().displayName(),
                "player", target.getName());
    }

    private void inspect(Player player) {

        Optional<Weapon> held = resolver.held(player);
        if (held.isEmpty()) {
            lang.send(player, "inspect.none");
            return;
        }
        var def = held.get().def();
        lang.send(player, "inspect.weapon", "name", def.displayName(), "id", def.id(), "damage", def.damage(),
                "reach", def.reach(), "speed", def.speed(), "stamina", def.stamina());
        lang.send(player, "inspect.you", "speed", Math.round(engine.rhythm(player) * 100) / 100.0, "penetration",
                Math.round(engine.penetration(player) * 100));
        describe(player, held.get().family());
        if (!engine.active(player)) {
            lang.send(player, "inspect.world_disabled");
        }
    }

    /** Las armas que Combat sabe crear. */
    public List<String> giveable() {
        return catalog.all().stream().filter(w -> w.def().item() != null).map(w -> w.def().id()).toList();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {

        String last = args.length == 0 ? "" : args[args.length - 1];
        if (args.length <= 1) {
            return TabCompleteUtil.filter(last, Stream.concat(PLAYER.stream(),
                    ADMIN.stream().filter(s -> sender.hasPermission("rpgcombat.admin." + s))).toList());
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("weapons") && args.length == 2) {
            return TabCompleteUtil.filter(last, families.get().stream().map(Moveset::id).toList());
        }
        if (sub.equals("mastery")) {
            return mastery.complete(sender, args);
        }
        if (sub.equals("give") && sender.hasPermission("rpgcombat.admin.give")) {
            return switch (args.length) {
                case 2 -> TabCompleteUtil.onlinePlayerNames(last);
                case 3 -> TabCompleteUtil.filter(last, giveable());
                default -> List.of();
            };
        }
        return List.of();
    }
}
