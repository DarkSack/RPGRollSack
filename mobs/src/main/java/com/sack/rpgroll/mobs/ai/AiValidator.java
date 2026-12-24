package com.sack.rpgroll.mobs.ai;

import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Lo que está mal en los perfiles de IA, para {@code /mobadmin overhaul validate}. */
public final class AiValidator {

    /** El perfil que pide una criatura y el tipo que lleva debajo. */
    public record Use(String profile, String entityType) {
    }

    private AiValidator() {
    }

    /** @param uses quién lo pide y qué pide */
    public static List<String> validate(Collection<AiProfile> profiles, AiRules rules, Map<String, Use> uses) {

        List<String> problems = new ArrayList<>();
        Set<String> ids = profiles.stream().map(AiProfile::id).collect(Collectors.toSet());
        profiles.forEach(profile -> profile.warnings().forEach(warning -> problems.add(
                "perfil de IA " + profile.id() + ": " + warning)));
        rules.problems().forEach(problem -> problems.add("ai/_rules.yml: " + problem));
        rules.types().values().stream().distinct().filter(id -> !ids.contains(id)).forEach(id -> problems.add(
                "ai/_rules.yml: el perfil '" + id + "' no está en ai/"));
        uses.forEach((who, use) -> {
            if (use.profile() == null || use.profile().equals("none")) {
                return;
            }
            if (!ids.contains(use.profile())) {
                problems.add(who + ": el perfil de IA '" + use.profile() + "' no está en ai/");
            } else if (decidesAlone(use.entityType(), who.startsWith("mob "))) {
                problems.add(who + ": " + use.entityType() + " decide por su cuenta: su perfil de IA no hará nada");
            }
        });
        return problems;
    }

    private static boolean decidesAlone(String type, boolean own) {
        try {
            return AiRules.control(EntityType.valueOf(type), own) == AiRules.Control.NONE;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

}
