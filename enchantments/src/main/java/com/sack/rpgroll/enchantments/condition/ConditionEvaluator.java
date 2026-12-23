package com.sack.rpgroll.enchantments.condition;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Boss;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evalúa las condiciones de texto de un encantamiento (ej.
 * "player.health &lt; 10", "world == world_nether", "weather == STORM",
 * "target.type == ZOMBIE", "player.hasPermission(rpg.vip)", "player.sneaking == false",
 * "player.shieldticks <= 8", "target.type in ZOMBIE, HUSK",
 * "target.health <= target.maxhealth * 0.3 || target.burning == true"). No es un
 * lenguaje de expresiones completo — cubre exactamente las rutas de acceso
 * y operadores que necesita el sistema de encantamientos, nada más.
 */
public class ConditionEvaluator {

    private static final Pattern FUNCTION_CALL = Pattern.compile("^(\\w+)\\.(\\w+)\\(([^()]*)\\)$");
    private static final Pattern COMPARISON = Pattern.compile("^(.+?)\\s*(==|!=|<=|>=|<|>)\\s*(.+)$");
    private static final Pattern IN_LIST = Pattern.compile("^(\\S+)\\s+(not in|in)\\s+(.+)$");

    /** Todas las condiciones deben cumplirse (AND). Lista vacía siempre pasa. */
    public boolean evaluateAll(List<String> conditions, ConditionContext context) {

        for (String condition : conditions) {
            if (!evaluate(condition, context)) {
                return false;
            }
        }

        return true;
    }

    /** Una condición, con {@code ||} (o) y {@code &&} (y); la "y" agrupa primero. */
    public boolean evaluate(String rawCondition, ConditionContext context) {

        for (String option : rawCondition.split("\\|\\|")) {

            boolean all = true;

            for (String part : option.split("&&")) {
                if (!evaluateOne(part.trim(), context)) {
                    all = false;
                    break;
                }
            }

            if (all) {
                return true;
            }
        }

        return false;
    }

    private boolean evaluateOne(String condition, ConditionContext context) {

        Matcher functionMatcher = FUNCTION_CALL.matcher(condition);
        if (functionMatcher.matches()) {
            return evaluateFunction(functionMatcher.group(1), functionMatcher.group(2),
                    functionMatcher.group(3), context);
        }

        Matcher listMatcher = IN_LIST.matcher(condition);
        if (listMatcher.matches()) {
            return evaluateList(listMatcher.group(1), listMatcher.group(2).equals("in"), listMatcher.group(3), context);
        }

        Matcher comparisonMatcher = COMPARISON.matcher(condition);
        if (comparisonMatcher.matches()) {
            return evaluateComparison(comparisonMatcher.group(1).trim(), comparisonMatcher.group(2),
                    comparisonMatcher.group(3), context);
        }

        return false;
    }

    /** {@code target.type in ZOMBIE, HUSK}: vale con que coincida uno. */
    private boolean evaluateList(String path, boolean wanted, String options, ConditionContext context) {

        Object value = resolve(path, context);

        if (value == null) {
            return false;
        }

        for (String option : options.split(",")) {
            if (value.toString().equalsIgnoreCase(option.trim())) {
                return wanted;
            }
        }

        return !wanted;
    }

    private boolean evaluateFunction(String subject, String method, String arg, ConditionContext context) {

        if (subject.equals("player") && method.equals("hasPermission")) {
            return context.player().hasPermission(arg.trim());
        }

        if (method.equals("hasEffect")) {
            LivingEntity who = subject.equals("target") ? context.target() : context.player();
            PotionEffectType type = Registry.EFFECT.get(
                    NamespacedKey.minecraft(arg.trim().toLowerCase(Locale.ROOT)));
            return who != null && type != null && who.hasPotionEffect(type);
        }

        return false;
    }

    private boolean evaluateComparison(String leftPath, String operator, String rightRaw, ConditionContext context) {

        Object left = resolve(leftPath, context);

        if (left == null) {
            double computed = Formula.eval(leftPath, name -> number(name, context));
            if (Double.isNaN(computed)) {
                return false;
            }
            left = computed;
        }

        String right = rightRaw.trim();

        if (left instanceof Number leftNumber) {
            double rightNumber = Formula.eval(right, name -> number(name, context));
            return !Double.isNaN(rightNumber) && compareNumbers(leftNumber.doubleValue(), operator, rightNumber);
        }

        String leftText = left.toString();

        return switch (operator) {
            case "==" -> leftText.equalsIgnoreCase(right);
            case "!=" -> !leftText.equalsIgnoreCase(right);
            default -> false;
        };
    }

    private boolean compareNumbers(double left, String operator, double right) {
        return switch (operator) {
            case "==" -> left == right;
            case "!=" -> left != right;
            case "<" -> left < right;
            case "<=" -> left <= right;
            case ">" -> left > right;
            case ">=" -> left >= right;
            default -> false;
        };
    }

    /**
     * El valor de un nombre dentro de una fórmula: primero los datos del nivel ({@code levels}), luego
     * {@code level} y luego las mismas rutas que usan las condiciones. Null si no es un número.
     */
    public static Double number(String name, ConditionContext context) {

        Double fromLevel = context.levelData().get(name);

        if (fromLevel != null) {
            return fromLevel;
        }

        return resolve(name, context) instanceof Number number ? number.doubleValue() : null;
    }

    private static Object resolve(String path, ConditionContext context) {

        Player player = context.player();
        LivingEntity target = context.target();
        String key = path.toLowerCase(Locale.ROOT);

        if (key.startsWith("target.") && target == null) {
            return null;
        }

        return switch (key) {
            case "level" -> (double) context.level();
            case "player.health" -> player.getHealth();
            case "player.maxhealth" -> maxHealth(player);
            case "player.healthpercent" -> percent(player);
            case "player.level" -> rpgLevel(player);
            case "player.xplevel" -> (double) player.getLevel();
            case "player.foodlevel" -> (double) player.getFoodLevel();
            case "player.sneaking" -> String.valueOf(player.isSneaking());
            case "player.sprinting" -> String.valueOf(player.isSprinting());
            case "player.swimming" -> String.valueOf(player.isSwimming());
            case "player.gliding" -> String.valueOf(player.isGliding());
            case "player.blocking" -> String.valueOf(player.isBlocking());
            case "player.inwater" -> String.valueOf(player.isInWater());
            case "player.burning" -> String.valueOf(player.getFireTicks() > 0);
            case "player.falling" -> String.valueOf(player.getFallDistance() > 0 && !player.isGliding());
            case "player.gamemode" -> player.getGameMode().name();
            case "player.y" -> player.getLocation().getY();
            case "player.light" -> (double) player.getLocation().getBlock().getLightLevel();
            case "player.biome" -> player.getLocation().getBlock().getBiome().getKey().getKey();
            // Ticks que lleva el escudo levantado: para paradas justo al bloquear.
            case "player.shieldticks" -> player.isBlocking() ? (double) player.getActiveItemUsedTime() : null;
            case "world" -> player.getWorld().getName();
            case "dimension" -> player.getWorld().getEnvironment().name();
            case "time" -> player.getWorld().isDayTime() ? "DAY" : "NIGHT";
            case "weather" -> resolveWeather(player.getWorld());
            case "target.type" -> target.getType().name();
            case "target.health" -> target.getHealth();
            case "target.maxhealth" -> maxHealth(target);
            case "target.healthpercent" -> percent(target);
            case "target.player" -> String.valueOf(target instanceof Player);
            case "target.undead" -> String.valueOf(Tag.ENTITY_TYPES_UNDEAD.isTagged(target.getType()));
            case "target.boss" -> String.valueOf(target instanceof Boss);
            case "target.burning" -> String.valueOf(target.getFireTicks() > 0);
            case "target.inwater" -> String.valueOf(target.isInWater());
            case "target.behind" -> String.valueOf(behind(player, target));
            case "target.distance" -> target.getWorld().equals(player.getWorld())
                    ? target.getLocation().distance(player.getLocation()) : null;
            case "hit.damage" -> context.event() instanceof EntityDamageEvent hit ? hit.getDamage() : null;
            case "hit.final" -> context.event() instanceof EntityDamageEvent hit ? hit.getFinalDamage() : null;
            case "hit.cause" -> context.event() instanceof EntityDamageEvent hit ? hit.getCause().name() : null;
            case "hit.critical" -> context.event() instanceof EntityDamageByEntityEvent hit
                    ? String.valueOf(hit.isCritical()) : null;
            case "block.type" -> block(context.event());
            case "potion.type" -> context.event() instanceof EntityPotionEffectEvent potion
                    ? potion.getModifiedType().getKey().getKey() : null;
            case "potion.harmful" -> context.event() instanceof EntityPotionEffectEvent potion
                    ? String.valueOf(potion.getModifiedType().getCategory() == PotionEffectTypeCategory.HARMFUL)
                    : null;
            case "item.type" -> context.item() == null ? null : context.item().getType().name();
            case "item.durabilitypercent" -> durability(context.item());
            default -> null;
        };
    }

    private static double maxHealth(LivingEntity entity) {
        AttributeInstance max = entity.getAttribute(Attribute.MAX_HEALTH);
        return max == null ? 20 : max.getValue();
    }

    private static double percent(LivingEntity entity) {
        return 100 * entity.getHealth() / Math.max(1, maxHealth(entity));
    }

    /** El jugador le pega por la espalda: los dos miran más o menos hacia el mismo lado. */
    private static boolean behind(Player player, LivingEntity target) {
        Vector look = target.getLocation().getDirection().setY(0);
        Vector hit = target.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
        return look.lengthSquared() > 1.0E-4 && hit.lengthSquared() > 1.0E-4
                && look.normalize().dot(hit.normalize()) > 0.5;
    }

    private static String block(Event event) {
        if (event instanceof BlockDropItemEvent drop) {
            return drop.getBlockState().getType().name();
        }
        if (event instanceof BlockEvent blockEvent) {
            return blockEvent.getBlock().getType().name();
        }
        return event instanceof PlayerInteractEvent interact && interact.getClickedBlock() != null
                ? interact.getClickedBlock().getType().name() : null;
    }

    private static Double durability(ItemStack item) {
        if (item == null || !(item.getItemMeta() instanceof Damageable meta)) {
            return null;
        }
        int max = meta.hasMaxDamage() ? meta.getMaxDamage() : item.getType().getMaxDurability();
        return max <= 0 ? 100.0 : 100.0 * (max - meta.getDamage()) / max;
    }

    private static String resolveWeather(World world) {

        if (world.isThundering()) {
            return "STORM";
        }

        return world.hasStorm() ? "RAIN" : "CLEAR";
    }

    /**
     * {@code player.level} es el nivel de RPGRoll, igual que en las
     * condiciones de Quests y que en los {@code requirements} de los ítems.
     * Antes aquí era el nivel de experiencia vanilla, así que la misma
     * expresión significaba cosas distintas según el módulo. El vanilla sigue
     * disponible como {@code player.xplevel}.
     */
    private static Double rpgLevel(Player player) {

        if (player == null) {
            return null;
        }

        return com.sack.rpgroll.common.character.Characters.get()
                .map(characters -> (double) characters.level(player.getUniqueId()))
                .orElse(null);
    }

}
