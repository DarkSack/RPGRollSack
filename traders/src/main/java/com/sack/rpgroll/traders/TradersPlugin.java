package com.sack.rpgroll.traders;

import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.traders.command.TradersCommand;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.Currencies;
import com.sack.rpgroll.traders.currency.NoCurrency;
import com.sack.rpgroll.traders.gui.HubMenu;
import com.sack.rpgroll.traders.gui.ShopMenu;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.listener.SessionListener;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.Database;
import com.sack.rpgroll.traders.storage.Dialect;
import com.sack.rpgroll.traders.storage.SqlTradeStore;
import com.sack.rpgroll.traders.trade.Reconciler;
import com.sack.rpgroll.traders.trade.TradeEngine;
import com.sack.rpgroll.traders.trade.TradeTransactionService;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

public final class TradersPlugin extends JavaPlugin {

    private YamlLoader yaml;
    private LangManager lang;
    private Database database;
    private SqlTradeStore store;
    private StockService stock;
    private TraderRegistry registry;
    private TradeEngine engine;
    private TradeTransactionService transactions;
    private volatile CurrencyAdapter currency = new NoCurrency();

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        ResourceCopier copier = new ResourceCopier(this);
        copier.copyFiles(List.of(new ResourceFile("config.yml", "config.yml", true)));
        copier.copyDirectories(List.of("traders", "trades"));
        yaml = new YamlLoader(this);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        YamlConfiguration config = yaml.loadConfig("config.yml");

        try {
            database = openDatabase(config.getConfigurationSection("storage"));
        } catch (SQLException | RuntimeException e) {
            getLogger().log(Level.SEVERE, "✘ No se pudo abrir la base de datos; RPGRoll-Traders se desactiva.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Clock clock = Clock.systemUTC();
        store = new SqlTradeStore(database, getLogger());
        stock = new StockService(store, clock, Duration.ofSeconds(Math.max(1, config.getInt("reserve-seconds", 15))));
        stock.load();

        ItemFactory items = new ItemFactory();
        ItemMatcher matcher = new ItemMatcher(items);
        QuoteBook quotes = new QuoteBook(clock, Duration.ofSeconds(Math.max(5, config.getInt("quote-ttl-seconds", 30))));
        transactions = new TradeTransactionService(store, stock, quotes, currency, items, new ItemCodec(), clock,
                Math.max(0, config.getDouble("quote-tolerance", 0.0)));
        int closed = new Reconciler(store, transactions.mailbox(), clock).reconcile();
        if (closed > 0) {
            getLogger().warning("• " + closed + " intercambio(s) a medias del último apagado: cerrados (lo cobrado"
                    + " y no entregado está en el buzón de cada jugador).");
        }

        registry = new TraderRegistry(this, yaml, getLogger());
        engine = new TradeEngine(registry, stock, () -> currency, items, getLogger());
        reload();

        TradersServices services = new TradersServices(registry, engine, stock, quotes, transactions,
                transactions.mailbox(), matcher, items, lang, store, () -> currency,
                task -> getServer().getScheduler().runTask(this, task));

        // Economy y Vault registran sus servicios en su propio onEnable: se elige la moneda un tick después.
        getServer().getScheduler().runTask(this, () -> {
            currency = Currencies.select(getServer().getPluginManager());
            transactions.currency(currency);
            getLogger().info("Moneda: " + currency.name() + ".");
        });

        // Con la base caída, reconectar y guardar lo pendiente aunque nadie comercie.
        getServer().getScheduler().runTaskTimer(this, store::available, 600L, 600L);

        getServer().getPluginManager().registerEvents(new SessionListener(this, services), this);
        TradersCommand command = new TradersCommand(services, this::reload, new TradersCommand.Menus() {
            @Override
            public void shop(Player player, TraderDef trader) {
                new ShopMenu(player, services, trader, 0).open();
            }

            @Override
            public void hub(Player player) {
                new HubMenu(player, services).open();
            }

            @Override
            public void history(Player player) {
                HubMenu.history(player, services);
            }
        }, name -> getServer().getPlayerExact(name),
                () -> getServer().getOnlinePlayers().stream().map(Player::getName).toList());
        BrigadierCommands.register(this, "rpgtraders", "Comerciantes de RPGRoll", List.of(), command, command,
                "rpgtraders.use");

        getLogger().info("✔ RPGRoll-Traders habilitado. " + registry.traders().size() + " comerciante(s).");
    }

    /** Registro e idioma. Base de datos, presupuestos y reservas se leen solo al arrancar. */
    private void reload() {
        lang.reload(yaml.loadConfig("config.yml").getString("language", "es"));
        registry.reload();
        engine.forgetWarnings();
    }

    private Database openDatabase(ConfigurationSection storage) throws SQLException {
        String type = storage == null ? "sqlite" : storage.getString("type", "sqlite").toLowerCase(Locale.ROOT);
        if (type.equals("mysql") || type.equals("mariadb")) {
            String url = Database.mysqlUrl(storage.getString("mysql.host", "localhost"),
                    storage.getInt("mysql.port", 3306), storage.getString("mysql.database", "rpgrolltraders"));
            return Database.open(Dialect.MYSQL, url, storage.getString("mysql.user", "root"),
                    storage.getString("mysql.password", ""), getLogger());
        }
        String file = storage == null ? "data.db" : storage.getString("sqlite.file", "data.db");
        getDataFolder().mkdirs();
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + new File(getDataFolder(), file).getAbsolutePath(), "",
                "", getLogger());
    }

    @Override
    public void onDisable() {
        if (stock != null) {
            stock.releaseAll();
        }
        if (store != null) {
            store.flush();
        }
        if (database != null) {
            database.close();
        }
    }
}
