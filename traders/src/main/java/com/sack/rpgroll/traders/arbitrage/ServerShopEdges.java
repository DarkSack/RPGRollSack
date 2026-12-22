package com.sack.rpgroll.traders.arbitrage;

import com.sack.rpgroll.economy.api.EconomyAPI;
import com.sack.rpgroll.economy.market.MarketProduct;
import com.sack.rpgroll.economy.servershop.ServerShopCategory;
import com.sack.rpgroll.economy.servershop.ServerShopCategoryParser;
import com.sack.rpgroll.economy.servershop.ServerShopEntry;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * La tienda del servidor de RPGRoll-Economy. Solo se carga si el plugin está activo. EconomyAPI no da acceso a ella, así
 * que se leen sus archivos. De los productos del mercado se usa el precio base, no el del momento.
 */
public final class ServerShopEdges {

    private ServerShopEdges() {
    }

    public static List<Edge> read(Plugin economy, UnaryOperator<String> currencyId) {
        return read(economy.getDataFolder().toPath().resolve("server-shop"),
                id -> EconomyAPI.get().market().get(id).map(MarketProduct::basePrice).map(OptionalDouble::of)
                        .orElse(OptionalDouble.empty()),
                economy.getConfig().getDouble("server-shop.market-sell-ratio", 0.4),
                economy.getConfig().getDouble("server-shop.player-prices.max-discount", 25) / 100, currencyId);
    }

    static List<Edge> read(Path folder, Function<String, OptionalDouble> basePrice, double sellRatio,
                           double maxDiscount, UnaryOperator<String> currencyId) {
        List<Edge> out = new ArrayList<>();
        for (Path file : files(folder)) {
            ServerShopCategory section;
            try {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.load(file.toFile());
                section = new ServerShopCategoryParser(bad -> { }).parse(yaml); // de lo mal escrito ya avisa Economy
            } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
                continue;
            }
            String money = Edge.MONEY + currencyId.apply(section.currency());
            for (ServerShopEntry entry : section.entries()) {
                add(out, "/tienda " + section.id(), money, entry, basePrice, sellRatio, maxDiscount);
            }
        }
        return out;
    }

    private static List<Path> files(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> list = Files.list(folder)) {
            return list.filter(p -> p.toString().toLowerCase(Locale.ROOT).endsWith(".yml")
                    && !p.getFileName().toString().startsWith("_")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Las mismas cuentas que ServerShopService, con todo el descuento que Economy permite. */
    private static void add(List<Edge> out, String label, String money, ServerShopEntry entry,
                            Function<String, OptionalDouble> basePrice, double sellRatio, double maxDiscount) {
        String item = switch (entry.kind()) {
            case MATERIAL -> "minecraft:" + entry.key().toLowerCase(Locale.ROOT);
            case ITEM -> "item:" + entry.key();
            case FURNITURE -> "mueble:" + entry.key();
            case POTION -> entry.form().toLowerCase(Locale.ROOT) + ":" + entry.key().toLowerCase(Locale.ROOT);
            case BOOK -> "book:" + entry.key().toLowerCase(Locale.ROOT) + "/" + entry.level();
            default -> null; // spawners y libros de RPGRoll-Enchantments: no hay una referencia que los distinga
        };
        if (item == null) {
            return;
        }
        OptionalDouble market = entry.market() == null ? OptionalDouble.empty() : basePrice.apply(entry.market());
        double buy = market.isPresent() ? market.getAsDouble() * entry.amount() : entry.buy();
        double sell = market.isPresent() ? market.getAsDouble() * entry.amount() * sellRatio : entry.sell();
        double cheapest = buy * (1 - maxDiscount);
        if (buy > 0) {
            out.add(new Edge(label, null, 0, cheapest > 0 ? Map.of(money, cheapest) : Map.of(), item, entry.amount()));
        }
        double best = sell * (1 + maxDiscount);
        if (buy > 0) {
            best = Math.min(best, cheapest);
        }
        if (entry.sellable() && best > 0) {
            out.add(new Edge(label, null, 0, Map.of(item, (double) entry.amount()), money, best));
        }
    }
}
