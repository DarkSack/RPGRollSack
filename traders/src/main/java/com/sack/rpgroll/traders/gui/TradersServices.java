package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.TradeStore;
import com.sack.rpgroll.traders.trade.Mailbox;
import com.sack.rpgroll.traders.trade.TradeEngine;
import com.sack.rpgroll.traders.trade.TradeTransactionService;

import java.util.function.Supplier;

/** Lo que necesitan los menús y el comando. */
public record TradersServices(TraderRegistry registry, TradeEngine engine, StockService stock, QuoteBook quotes,
                              TradeTransactionService transactions, Mailbox mailbox, ItemMatcher matcher,
                              ItemFactory items, LangManager lang, TradeStore store,
                              Supplier<CurrencyAdapter> currency) {
}
