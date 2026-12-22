package com.sack.rpgroll.mobs.overhaul;

import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorManager;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitEngine;
import com.sack.rpgroll.mobs.overhaul.behavior.VariantHooks;
import com.sack.rpgroll.mobs.overhaul.behavior.VariantTicker;
import com.sack.rpgroll.mobs.overhaul.difficulty.DifficultyService;
import com.sack.rpgroll.mobs.overhaul.elite.EliteApplier;
import com.sack.rpgroll.mobs.overhaul.elite.EliteManager;
import com.sack.rpgroll.mobs.overhaul.elite.EliteRules;
import com.sack.rpgroll.mobs.overhaul.elite.EliteRuntime;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnManager;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnContextFactory;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnRuleEngine;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.rarity.MobRarities;
import com.sack.rpgroll.mobs.registry.ActionRegistry;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.function.Supplier;

/** Las piezas del overhaul, montadas una vez por {@code MobsPlugin} y compartidas por comando, API y recarga. */
public record Overhaul(
        JavaPlugin plugin,
        VariantManager variants,
        BehaviorManager behaviors,
        LootTableManager lootTables,
        ExtraSpawnManager extraSpawns,
        Supplier<VanillaEntityCatalog> catalog,
        VariantApplier applier,
        VariantRuntime runtime,
        SpawnCaps caps,
        SpawnContextFactory contexts,
        MobContextTags contextTags,
        SpawnRuleEngine spawns,
        VariantHooks hooks,
        VariantTicker ticker,
        TraitEngine traits,
        ActionRegistry actions,
        DifficultyService difficulty,
        EliteManager elites,
        EliteApplier eliteApplier,
        EliteRuntime eliteRuntime,
        SpawnCaps eliteCaps,
        Supplier<EliteRules> eliteRules,
        MobRarities rarities) {
}
