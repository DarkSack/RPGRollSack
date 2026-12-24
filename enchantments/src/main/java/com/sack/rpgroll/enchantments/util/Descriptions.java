package com.sack.rpgroll.enchantments.util;

import com.sack.rpgroll.enchantments.condition.Formula;
import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * La {@code description} de un encantamiento con los números de un nivel: {@code {percent}} sale de
 * {@code levels} y {@code {level * 5}} se calcula.
 */
public final class Descriptions {

    private static final Pattern VALUE = Pattern.compile("\\{([^}]+)}");

    private Descriptions() {
    }

    public static List<Component> of(CustomEnchantment enchantment, int level) {
        return enchantment.extras().description().stream()
                .map(line -> (Component) ComponentUtils.parse(fill(line, enchantment.dataFor(level), level))
                        .colorIfAbsent(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .toList();
    }

    static String fill(String line, Map<String, Double> data, int level) {
        return VALUE.matcher(line).replaceAll(match -> {
            double value = Formula.eval(match.group(1),
                    name -> name.equals("level") ? Double.valueOf(level) : data.get(name));
            return Matcher.quoteReplacement(Double.isNaN(value) ? match.group() : number(value));
        });
    }

    private static String number(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

}
