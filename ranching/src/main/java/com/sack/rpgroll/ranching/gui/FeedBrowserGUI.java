package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.nutrition.Feed;
import com.sack.rpgroll.ranching.core.nutrition.FeedManager;
import com.sack.rpgroll.ranching.core.nutrition.FeedQuality;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

public class FeedBrowserGUI extends ContentBrowser<Feed> {

    static final String BACKGROUND = "alimentos_admin";

    private final FeedManager feedManager;

    public FeedBrowserGUI(Player player, FeedManager feedManager, ChatPromptManager chatPromptManager, Runnable onBack)
            {
        super(player, BACKGROUND, "feed", "feeds", chatPromptManager, feedManager::getAll, onBack);
        this.feedManager = feedManager;
    }

    @Override
    String name(Feed feed) {
        return feed.displayName();
    }

    @Override
    Material icon(Feed feed) {
        return SpeciesBrowserGUI.parseMaterial(feed.icon(), Material.WHEAT);
    }

    @Override
    List<String> summary(Feed feed) {
        return List.of(lang.raw("gui.feed.browser.quality_line", "quality", feed.quality()));
    }

    @Override
    void edit(Feed feed) {
        new FeedEditorGUI(player, feed, feedManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        feedManager.save(new Feed(id, id, "WHEAT", "", FeedQuality.COMMON, Set.of(), 20, 0, 0, 0));
    }
}
