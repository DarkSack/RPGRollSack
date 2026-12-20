package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * {@code sounds:} de una variante. Con la sección, la criatura vanilla calla y suenan estos; el que falte no suena.
 *
 * @param every cada cuántos segundos, de media, suena {@code ambient}
 */
public record VariantSounds(String ambient, String hurt, String death, double every, float volume, float pitch) {

    /** {@code null} sin la sección. */
    static VariantSounds from(ConfigurationSection section) {
        return section == null ? null : new VariantSounds(section.getString("ambient"), section.getString("hurt"),
                section.getString("death"), Math.max(1, section.getDouble("every", 8)),
                (float) section.getDouble("volume", 1), (float) section.getDouble("pitch", 1));
    }

    public Stream<String> names() {
        return Stream.of(ambient, hurt, death).filter(Objects::nonNull);
    }
}
