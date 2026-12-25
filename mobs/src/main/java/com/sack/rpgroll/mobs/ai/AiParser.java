package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.attack.AttackParser;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Lee un perfil de {@code ai/}. Solo {@code id} es obligatorio; lo absurdo se recorta y se avisa. */
public final class AiParser implements ContentParser<AiProfile> {

    @Override
    public AiProfile parse(YamlConfiguration yaml) {

        String id = yaml.getString("id", "").trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("perfil de IA con 'id' vacío o con algo más que a-z, 0-9, _ . -: '" + id + "'");
        }
        String style = yaml.getString("style", "CHARGE").trim().toUpperCase(Locale.ROOT);
        if (Arrays.stream(AiProfile.Style.values()).noneMatch(value -> value.name().equals(style))) {
            throw new IllegalArgumentException("perfil de IA '" + id + "': no existe el estilo " + style + "; hay "
                    + Arrays.toString(AiProfile.Style.values()));
        }

        Reader in = new Reader(yaml);
        AiProfile profile = new AiProfile(id, AiProfile.Style.valueOf(style),
                new AiProfile.Senses(in.number("senses.sight", 0, 0, 64), in.number("senses.fov", 160, 30, 360),
                        in.number("senses.hearing", 12, 0, 48), in.time("senses.notice", 400),
                        in.time("senses.memory", 10_000), in.flag("senses.track", false)),
                new AiProfile.Target(in.number("target.distance", 1, 0, 10), in.number("target.damage", 1, 0, 10),
                        in.number("target.weak", 0, 0, 10), in.number("target.healing", 0, 0, 10),
                        in.time("target.stick", 4000)),
                new AiProfile.Move(in.number("move.min", 0, 0, 24), in.number("move.speed", 1, 0.1, 3),
                        in.number("move.retreat-speed", 1.1, 0.1, 3), in.number("move.circle", 4.5, 2, 16),
                        in.flag("move.flank-shield", true), in.flag("move.zigzag", true), in.time("move.rest", 1500),
                        in.time("move.patience", 5000), in.time("move.dodge", 0), in.number("move.intercept", 0, 0, 1)),
                new AiProfile.Group(in.number("group.alert", 16, 0, 48), (int) in.number("group.attackers", 0, 0, 20),
                        Math.max(500, in.time("group.turn", 3000)), in.flag("group.protect", false),
                        in.flag("group.surround", false), in.number("group.surround-speed", 1, 0.1, 3)),
                new AiProfile.Flee(in.number("flee.health", 0, 0, 100) / 100, in.time("flee.for", 6000),
                        (int) in.number("flee.times", 1, 0, 10)),
                new AiProfile.Stuck(in.time("stuck.after", 4000), in.number("stuck.leap", 3, 0, 6),
                        in.flag("stuck.cover", true)),
                in.number("home.radius", 0, 0, 256), in.flag("avoid-blasts", true), in.warnings);
        in.unknown();
        return profile;
    }

    /** Apunta qué claves se leen, para avisar de las que sobran. */
    private static final class Reader {

        private final YamlConfiguration yaml;
        private final Set<String> read = new HashSet<>(Set.of("id", "style"));
        private final List<String> warnings = new ArrayList<>();

        private Reader(YamlConfiguration yaml) {
            this.yaml = yaml;
        }

        private double number(String key, double fallback, double min, double max) {
            read.add(key);
            double value = yaml.getDouble(key, fallback);
            double used = Double.isNaN(value) ? fallback : Math.clamp(value, min, max);
            if (used != value) {
                warnings.add(key + " " + value + " no vale (de " + min + " a " + max + "): se usa " + used);
            }
            return used;
        }

        private long time(String key, long fallback) {
            read.add(key);
            String raw = yaml.getString(key);
            long value = AttackParser.millis(raw, -1);
            if (raw != null && value < 0) {
                warnings.add(key + " '" + raw + "' no es un tiempo (4s, 500ms)");
            }
            return value < 0 ? fallback : value;
        }

        private boolean flag(String key, boolean fallback) {
            read.add(key);
            return yaml.getBoolean(key, fallback);
        }

        private void unknown() {
            yaml.getKeys(true).stream().filter(key -> !yaml.isConfigurationSection(key) && !read.contains(key))
                    .forEach(key -> warnings.add("no existe '" + key + "'"));
        }
    }

}
