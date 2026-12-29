package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.Pockets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/** {@code /rpgu admin disk}: ver los discos de alguien y volver a dar uno que se perdió. Quien llama ya miró el permiso. */
public final class DiskRescue {
    private static final String COMMAND = "/rpgu admin disk restore ";
    /** Los que enseña como mucho. */
    static final int SHOWN = 20;

    private final LangManager lang;
    private final DiskStore disks;
    private final DiskItems items;
    private final Stacks stacks;
    private final PlayerSaves saves;
    private final AuditLog audit;
    private final Function<String, OfflinePlayer> find;
    private final Function<UUID, Player> online;
    private final IntSupplier days;
    private final LongSupplier clock;

    /**
     * @param find   a alguien que ya jugó aquí, por su nombre; null si no
     * @param online a alguien conectado; null si no lo está
     * @param days   cuántos se guarda uno perdido
     */
    public DiskRescue(LangManager lang, DiskStore disks, DiskItems items, Stacks stacks, PlayerSaves saves, AuditLog audit,
                      Function<String, OfflinePlayer> find, Function<UUID, Player> online, IntSupplier days, LongSupplier clock) {
        this.lang = lang;
        this.disks = disks;
        this.items = items;
        this.stacks = stacks;
        this.saves = saves;
        this.audit = audit;
        this.find = find;
        this.online = online;
        this.days = days;
        this.clock = clock;
    }

    /** @param a lo que sigue a {@code disk} */
    public void handle(CommandSender s, String[] a) {
        String sub = a.length < 2 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> list(s, a[1]);
            case "restore" -> restore(s, a[1], a.length > 2 && a[2].equalsIgnoreCase("confirm"));
            default -> lang.send(s, "rpgu.disk.usage");
        }
    }

    private void list(CommandSender s, String name) {
        OfflinePlayer who = find.apply(name);
        if (who == null) {
            lang.send(s, "rpgu.player_unknown", "player", name);
            return;
        }
        disks.heldBy(who.getUniqueId()).whenComplete((all, ex) -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            lang.send(s, "rpgu.disk.head", "player", name, "count", all.size());
            // Los perdidos antes, y de ellos el último
            List<Disk> sorted = all.stream().sorted(Comparator.comparing((Disk d) -> d.lostAt == null ? Long.MAX_VALUE : -d.lostAt)
                    .thenComparing(d -> d.drive != null)).toList();
            sorted.stream().limit(SHOWN).forEach(d -> {
                Component line = lang.component("rpgu.disk.line", "type", lang.component("device." + d.type() + ".name"), "state", state(d), "id", d.id());
                s.sendMessage(line.clickEvent(ClickEvent.suggestCommand(COMMAND + d.id())));
                items.lore(d).forEach(s::sendMessage);
            });
            if (sorted.size() > SHOWN) lang.send(s, "rpgu.disk.more", "count", sorted.size() - SHOWN);
        });
    }

    /** Sin decir dónde: quien lo pide puede no ser quien puede ir. */
    private Component state(Disk d) {
        if (d.drive != null) return lang.component("rpgu.disk.inside");
        if (d.lostAt == null) return lang.component("rpgu.disk.outside");
        long left = days.getAsInt() - TimeUnit.MILLISECONDS.toDays(clock.getAsLong() - d.lostAt);
        return lang.component("rpgu.disk.lost", "days", Math.max(0, left));
    }

    private void restore(CommandSender s, String text, boolean confirm) {
        UUID id;
        try {
            id = UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            lang.send(s, "rpgu.disk.usage");
            return;
        }
        if (!confirm) {
            lang.send(s, "rpgu.disk.confirm", "id", id);
            return;
        }
        disks.find(id).whenComplete((found, ex) -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            Disk d = found.orElse(null);
            if (d == null) {
                lang.send(s, "rpgu.disk.unknown", "id", id);
                return;
            }
            if (d.drive != null) {
                lang.send(s, "rpgu.disk.is_inside");
                return;
            }
            // Desde la consola, a quien lo tuvo el último
            Player to = s instanceof Player p ? p : d.holder == null ? null : online.apply(d.holder);
            if (to == null || !to.isConnected() || to.isDead()) {
                lang.send(s, "rpgu.disk.nobody");
                return;
            }
            if (java.util.Arrays.stream(to.getInventory().getStorageContents()).noneMatch(stacks::empty)) {
                lang.send(s, "rpgu.disk.full", "player", to.getName());
                return;
            }
            UUID before = d.holder;
            Pockets.give(to, items.with(d.type(), disks.renew(id, to.getUniqueId()), d), 1, stacks);
            saves.touch(to);
            audit.record(s.getName(), "disk.admin.restore", id.toString(), d.type() + " " + before + " \u2192 " + to.getName());
            lang.send(s, "rpgu.disk.restored", "player", to.getName());
        });
    }
}
