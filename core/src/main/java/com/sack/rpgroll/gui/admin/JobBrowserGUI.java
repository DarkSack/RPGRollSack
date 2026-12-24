package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gameplay.job.Job;
import com.sack.rpgroll.gameplay.job.JobManager;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public class JobBrowserGUI extends ContentBrowser<Job> {

    static final String BACKGROUND = "oficios_admin";

    private final JobManager jobManager;

    public JobBrowserGUI(Player player, JobManager jobManager, ChatPromptManager chatPromptManager) {
        super(player, BACKGROUND, "job_browser_gui", chatPromptManager, jobManager::getAll);
        this.jobManager = jobManager;
    }

    @Override
    Material icon() {
        return Material.IRON_PICKAXE;
    }

    @Override
    Component summary(Job job) {
        return lang.component("job_browser_gui.summary", "level", job.maxLevel(), "count", job.rewards().size());
    }

    @Override
    void edit(Job job) {
        new JobEditorGUI(player, job, jobManager, chatPromptManager, lang, this::open).open();
    }

    @Override
    void create(String id) {
        jobManager.save(new Job(id, id, "", "", List.of(), 50, 100, 1.4, Map.of(), 0, 0, 0, 0, 0));
    }

    @Override
    Component[] createLore() {
        return new Component[] { lang.component("job_browser_gui.create_new_lore") };
    }

}
