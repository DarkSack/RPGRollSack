package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.model.SpawnConditions.HourRange;
import com.sack.rpgroll.traders.model.SpawnConditions.Weather;
import com.sack.rpgroll.traders.model.SpawnDef;
import com.sack.rpgroll.traders.model.SpawnType;
import com.sack.rpgroll.traders.model.SummonDef;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DayOfWeek;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Lee el bloque {@code spawn:} de un comerciante. */
final class SpawnParser {

    private static final Pattern HOURS = Pattern.compile("(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})");

    private SpawnParser() {
    }

    /** @param faction la del comerciante; null = ninguna */
    static SpawnDef parse(String id, String faction, ConfigurationSection s) {
        SpawnType type = TraderParser.enumOf(SpawnType.class, s.getString("type", ""), "spawn.type", id);
        String level = s.getString("faction-reputation");
        check(level == null || faction != null, id, "faction-reputation necesita que el comerciante tenga faction");
        SpawnConditions c = new SpawnConditions(
                Set.copyOf(s.getStringList("worlds")),
                set(s, "biomes", SpawnParser::key),
                set(s, "environments", e -> TraderParser.enumOf(World.Environment.class, e, "spawn.environments", id)
                        .name()),
                set(s, "structures", SpawnParser::key),
                s.isSet("y-min") ? s.getInt("y-min") : null,
                s.isSet("y-max") ? s.getInt("y-max") : null,
                s.getInt("max-light", 15),
                s.isSet("hours") ? hours(id, s.getString("hours", "")) : null,
                set(s, "days", d -> TraderParser.enumOf(DayOfWeek.class, d, "spawn.days", id)),
                set(s, "weather", w -> TraderParser.enumOf(Weather.class, w, "spawn.weather", id)),
                s.getString("permission"),
                Math.max(0, s.getInt("min-players", 0)),
                level == null ? null : new SpawnConditions.FactionNeed(faction, level.trim().toLowerCase(Locale.ROOT)),
                set(s, "seasons", x -> x.trim().toLowerCase(Locale.ROOT)));

        check(c.yMin() == null || c.yMax() == null || c.yMin() <= c.yMax(), id, "y-min es mayor que y-max");
        check(c.maxLight() >= 0 && c.maxLight() <= 15, id, "max-light va de 0 a 15");
        check(type != SpawnType.BIOME || !c.biomes().isEmpty(), id, "type BIOME necesita biomes");
        check(type != SpawnType.DIMENSION || !c.environments().isEmpty(), id, "type DIMENSION necesita environments");
        check(type != SpawnType.STRUCTURE || !c.structures().isEmpty(), id, "type STRUCTURE necesita structures");

        SummonDef summon = null;
        if (type == SpawnType.SUMMONED) {
            String item = s.getString("summon.item");
            check(item != null && !item.isBlank(), id, "type SUMMONED necesita summon.item");
            summon = new SummonDef(ItemRef.parse(item), s.isSet("summon.cooldown")
                    ? duration(id, "summon.cooldown", s.getString("summon.cooldown", "")) : Duration.ZERO);
        }
        String event = s.getString("event", "").trim().toLowerCase(Locale.ROOT);
        check(type != SpawnType.EVENT || !event.isEmpty(), id, "type EVENT necesita event");
        return new SpawnDef(type, c, s.getString("rarity", "common").toLowerCase(Locale.ROOT),
                s.isSet("lifetime") ? duration(id, "lifetime", s.getString("lifetime", "")) : null, summon,
                type == SpawnType.EVENT ? event : null);
    }

    private static void check(boolean ok, String id, String message) {
        if (!ok) {
            throw new IllegalArgumentException(id + ": spawn: " + message);
        }
    }

    private static Duration duration(String id, String field, String raw) {
        try {
            return TraderParser.duration(raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(id + ": spawn." + field + " " + e.getMessage(), e);
        }
    }

    private static <T> Set<T> set(ConfigurationSection s, String path, Function<String, T> each) {
        List<String> raw = s.getStringList(path);
        return Set.copyOf(raw.stream().map(each).collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    private static String key(String raw) {
        String k = raw.trim().toLowerCase(Locale.ROOT);
        return k.contains(":") ? k : "minecraft:" + k;
    }

    private static HourRange hours(String id, String raw) {
        Matcher m = HOURS.matcher(raw.trim());
        check(m.matches(), id, "hours mal escrito: " + raw + " (ej. \"18:00-06:00\")");
        return new HourRange(tick(id, raw, m.group(1), m.group(2)), tick(id, raw, m.group(3), m.group(4)));
    }

    /** El día del juego empieza a las 06:00; una hora son 1000 ticks. */
    private static int tick(String id, String raw, String hour, String minute) {
        int h = Integer.parseInt(hour);
        int min = Integer.parseInt(minute);
        check(h < 24 && min < 60, id, "hours fuera de rango: " + raw);
        return ((h + 18) % 24) * 1000 + min * 1000 / 60;
    }
}
