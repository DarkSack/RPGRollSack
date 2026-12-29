package com.sack.rpgroll.cooking.command;

import com.sack.rpgroll.cooking.gui.AdminMenu;
import com.sack.rpgroll.cooking.gui.BookMenu;
import com.sack.rpgroll.cooking.gui.CookingServices;
import com.sack.rpgroll.cooking.gui.HubMenu;
import com.sack.rpgroll.cooking.gui.KitchenMenu;
import com.sack.rpgroll.cooking.gui.NutritionMenu;
import com.sack.rpgroll.cooking.gui.ProblemsMenu;
import com.sack.rpgroll.cooking.gui.ProfileMenu;
import com.sack.rpgroll.cooking.gui.RecipeMenu;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.registry.Problem;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** {@code /rpgcooking}: los menús para el jugador; dar ítems, validar y recargar para quien administra. */
public final class CookingCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER = List.of("menu", "recipes", "recipe", "nutrition", "profile", "kitchen");
    private static final List<String> ADMIN = List.of("give", "validate", "reload", "admin", "resetnutrition");
    private static final int MAX_GIVE = 2304;
    private static final int LISTED = 10;

    private final CookingServices s;
    private final Function<String, Player> players;
    private final Supplier<Collection<String>> playerNames;

    public CookingCommand(CookingServices s, Function<String, Player> players, Supplier<Collection<String>> playerNames) {
        this.s = s;
        this.players = players;
        this.playerNames = playerNames;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub) && !sender.hasPermission(CookingServices.ADMIN)) {
            s.lang().send(sender, "command.no_permission");
            return true;
        }
        switch (sub) {
            case "menu" -> asPlayer(sender, p -> new HubMenu(p, s).open());
            case "recipes" -> asPlayer(sender, p -> new BookMenu(p, s, BookMenu.Section.ALL, false).open());
            case "recipe" -> item(sender, args).ifPresent(item -> asPlayer(sender,
                    p -> new RecipeMenu(p, s, item.ref(), () -> new HubMenu(p, s).open()).open()));
            case "nutrition" -> asPlayer(sender, p -> new NutritionMenu(p, s).open());
            case "profile" -> asPlayer(sender, p -> new ProfileMenu(p, s).open());
            case "kitchen" -> asPlayer(sender, p -> KitchenMenu.here(p, s));
            case "admin" -> asPlayer(sender, p -> new AdminMenu(p, s).open());
            case "give" -> give(sender, args);
            case "resetnutrition" -> reset(sender, args.length < 2 ? "?" : args[1]);
            case "validate" -> list(sender, s.content().problems());
            case "reload" -> {
                List<Problem> problems = s.reload().get();
                if (problems.stream().anyMatch(Problem::unreadable)) {
                    s.lang().send(sender, "command.kept");
                } else {
                    s.lang().send(sender, "command.reloaded", "items", s.content().items().size(),
                            "recipes", s.content().recipes().size());
                }
                if (!problems.isEmpty()) {
                    list(sender, problems);
                }
            }
            default -> s.lang().send(sender, sender.hasPermission(CookingServices.ADMIN) ? "command.usage_admin" : "command.usage");
        }
        return true;
    }

    private void asPlayer(CommandSender sender, Consumer<Player> action) {
        if (sender instanceof Player player) {
            action.accept(player);
        } else {
            s.lang().send(sender, "command.player_only");
        }
    }

    private Optional<CookItem> item(CommandSender sender, String[] args) {
        String id = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        Optional<CookItem> found = s.content().item(id.startsWith(ItemRef.OWN + ":") ? id.substring(ItemRef.OWN.length() + 1) : id);
        if (found.isEmpty()) {
            String start = id.substring(0, Math.min(3, id.length()));
            String ideas = id.isEmpty() ? "" : String.join(", ", s.content().items().stream().map(CookItem::id)
                    .filter(i -> i.contains(id) || i.startsWith(start)).limit(5).toList());
            if (ideas.isEmpty()) {
                s.lang().send(sender, "command.no_item", "id", id);
            } else {
                s.lang().send(sender, "command.unknown_item", "id", id, "ideas", ideas);
            }
        }
        return found;
    }

    private void give(CommandSender sender, String[] args) {
        CookItem item = item(sender, args).orElse(null);
        if (item == null) {
            return;
        }
        int amount;
        try {
            amount = args.length < 3 ? 1 : Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            amount = 0;
        }
        if (amount < 1 || amount > MAX_GIVE) {
            s.lang().send(sender, "command.bad_amount", "max", MAX_GIVE);
            return;
        }
        Player target = args.length < 4 ? sender instanceof Player self ? self : null : players.apply(args[3]);
        if (target == null) {
            s.lang().send(sender, "command.no_player", "player", args.length < 4 ? "?" : args[3]);
            return;
        }
        for (int left = amount; left > 0; left -= item.maxStack()) {
            ItemStack stack = s.kitchen().items().fresh(item.ref(), Math.min(left, item.maxStack())).orElseThrow();
            target.getInventory().addItem(stack).values()
                    .forEach(rest -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
        }
        s.lang().send(sender, "command.given", "amount", amount, "item", item.name(s.language().get()), "player", target.getName());
    }

    private void reset(CommandSender sender, String name) {
        Player target = players.apply(name);
        if (target == null) {
            s.lang().send(sender, "command.no_player", "player", name);
            return;
        }
        s.nutrition().get().reset(target);
        s.lang().send(sender, "command.nutrition_reset", "player", target.getName());
    }

    private void list(CommandSender sender, List<Problem> problems) {
        if (problems.isEmpty()) {
            s.lang().send(sender, "problems.none");
            return;
        }
        s.lang().send(sender, "problems.count", "count", problems.size());
        problems.stream().limit(LISTED).forEach(p -> s.lang().send(sender, "problems.line", "where", Component.text(p.where()),
                "problem", ProblemsMenu.describe(s, p)));
        if (problems.size() > LISTED) {
            s.lang().send(sender, "problems.more", "count", problems.size() - LISTED);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        boolean admin = sender.hasPermission(CookingServices.ADMIN);
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        String sub = args[0].toLowerCase(Locale.ROOT);
        Stream<String> options = Stream.empty();
        if (args.length == 1) {
            options = Stream.concat(PLAYER.stream(), admin ? ADMIN.stream() : Stream.empty());
        } else if (args.length == 2 && (sub.equals("recipe") || sub.equals("give") && admin)) {
            options = s.content().items().stream().filter(i -> sub.equals("give") || !s.content().producing(i.ref()).isEmpty())
                    .map(CookItem::id).sorted();
        } else if (args.length == 3 && sub.equals("give") && admin) {
            options = Stream.of("1", "16", "64");
        } else if ((args.length == 4 && sub.equals("give") || args.length == 2 && sub.equals("resetnutrition")) && admin) {
            options = playerNames.get().stream();
        }
        return options.filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
