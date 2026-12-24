package com.sack.rpgroll.mobs.ai;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiValidatorTest {

    private static AiRules rules(String yaml) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return AiRules.from(config);
    }

    @Test
    void nothingWrong() throws Exception {
        assertEquals(List.of(), AiValidator.validate(List.of(BrainTest.profile("brute")), rules("types:\n  brute: [ZOMBIE]"),
                Map.of("mob x", new AiValidator.Use("brute", "HUSK"), "variante y", new AiValidator.Use("none", "SLIME"))));
    }

    @Test
    void everythingWrong() throws Exception {
        YamlConfiguration odd = new YamlConfiguration();
        odd.loadFromString("id: odd\nvolar: true");
        List<String> problems = AiValidator.validate(List.of(new AiParser().parse(odd)),
                rules("types:\n  ghost: [ZOMBIE, PIGLIN, NADA]"), new java.util.TreeMap<>(Map.of(
                        "mob x", new AiValidator.Use("nope", "HUSK"), "variante y", new AiValidator.Use("odd", "WARDEN"))));
        assertEquals(Set.of("perfil de IA odd: no existe 'volar'",
                "ai/_rules.yml: types.ghost: PIGLIN no existe o decide por su cuenta",
                "ai/_rules.yml: types.ghost: NADA no existe o decide por su cuenta",
                "ai/_rules.yml: el perfil 'ghost' no está en ai/",
                "mob x: el perfil de IA 'nope' no está en ai/",
                "variante y: WARDEN decide por su cuenta: su perfil de IA no hará nada"), Set.copyOf(problems));
    }

}
