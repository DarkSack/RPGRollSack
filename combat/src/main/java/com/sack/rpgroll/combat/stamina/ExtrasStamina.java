package com.sack.rpgroll.combat.stamina;

import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.extras.api.ExtrasAPI;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * La stamina de RPGRoll-Extras. Extras cobra un poco por cada golpe que hace daño ({@code consumption.attack});
 * como Combat cobra el ataque entero, ese cobro se repone al acabar el impacto.
 *
 * <p>Extras no recupera stamina en combate, la quita. Lo que gasta la pelea lo devuelve Combat al dejar de atacar
 * ({@link Refund}); si no, a los quince segundos todo golpe saldría débil hasta salir del combate.
 */
public final class ExtrasStamina implements StaminaPort {

    private static final String STAT = "stamina";
    private static final int REFUND_TICKS = 10;

    private final CombatSettings.Stamina settings;
    private final LongSupplier clock;
    private final double drain;
    private final Map<UUID, Refund> refunds = new HashMap<>();

    public ExtrasStamina(CombatSettings.Stamina settings, LongSupplier clock) {
        this.settings = settings;
        this.clock = clock;
        this.drain = combatDrain(YamlConfiguration.loadConfiguration(file()));
    }

    private static File file() {
        return new File(Bukkit.getPluginManager().getPlugin("RPGRoll-Extras").getDataFolder(), "stats/stamina.yml");
    }

    /** Lo que Extras quita por tick por estar en combate; 0 si no quita nada. */
    static double combatDrain(ConfigurationSection stat) {
        return stat.getMapList("regeneration").stream()
                .filter(rule -> "combat".equals(rule.get("condition")) && rule.get("amount") instanceof Number)
                .mapToDouble(rule -> Math.max(0, -((Number) rule.get("amount")).doubleValue())).sum()
                / Math.max(1, stat.getInt("regeneration-interval", 20));
    }

    /** Con Extras ya cargado: si tiene la stamina activada. Su API da 0 tanto si está vacía como si no existe. */
    public static boolean available() {
        return file().isFile() && YamlConfiguration.loadConfiguration(file()).getBoolean("enabled", true)
                && ExtrasAPI.isReady();
    }

    @Override
    public double value(Player player) {
        return ExtrasAPI.get().needs().get(player, STAT);
    }

    @Override
    public void spend(Player player, double amount) {
        if (settings.refundPerSecond() > 0) {
            refunds.computeIfAbsent(player.getUniqueId(), id -> new Refund(settings.refundPerSecond(),
                    settings.refundDelayTicks(), drain)).spent(Math.min(amount, value(player)), clock.getAsLong());
        }
        ExtrasAPI.get().needs().add(player, STAT, -amount);
    }

    @Override
    public void tick() {
        long now = clock.getAsLong();
        if (now % REFUND_TICKS != 0) {
            return;
        }
        refunds.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            Refund refund = entry.getValue();
            double back = refund.due(REFUND_TICKS, now);
            if (player != null && back > 0) {
                double before = value(player);
                ExtrasAPI.get().needs().add(player, STAT, back);
                if (value(player) <= before) {
                    refund.forgive();
                }
            }
            return player == null || refund.over(now);
        });
    }

    @Override
    public void forget(Player player) {
        refunds.remove(player.getUniqueId());
    }

    @Override
    public void restore(Player player, double value) {
        ExtrasAPI.get().needs().set(player, STAT, value);
    }
}
