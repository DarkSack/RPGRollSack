package com.sack.rpgroll.combat.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.combat.weapon.WeaponCatalog;
import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import com.sack.rpgroll.combat.engine.CombatEngine;
import com.sack.rpgroll.combat.gui.Menus;
import java.util.List;

class CombatCommandTest {

    private final LangManager lang = mock(LangManager.class);
    private final Runnable reload = mock(Runnable.class);
    private final CommandSender sender = mock(CommandSender.class);
    private final Menus menus = mock(Menus.class);
    private final CombatCommand command = new CombatCommand(List::of, new WeaponCatalog(), null, null, mock(CombatEngine.class), lang,
            menus, reload);

    private void run(String... args) {
        command.onCommand(sender, null, "rpgcombat", args);
    }

    @Test
    void eachAdminSubcommandNeedsItsOwnPermission() {
        when(sender.hasPermission("rpgcombat.admin.give")).thenReturn(true);
        run("reload");
        verify(reload, never()).run();
        verify(lang).send(sender, "general.no_permission");
        assertEquals(List.of("controls", "give", "mastery", "weapons"),
                command.onTabComplete(sender, null, "", new String[]{""}));
    }

    @Test
    void withPermissionItReloads() {
        when(sender.hasPermission("rpgcombat.admin.reload")).thenReturn(true);
        run("reload");
        verify(reload).run();
    }

    /** La consola no abre menús: recibe la ayuda y las listas por escrito. */
    @Test
    void thePlayerGetsMenusAndTheConsoleText() {
        Player player = mock(Player.class);
        command.onCommand(player, null, "rpgcombat", new String[0]);
        command.onCommand(player, null, "rpgcombat", new String[]{"weapons"});
        command.onCommand(player, null, "rpgcombat", new String[]{"controls"});
        verify(menus).hub(player);
        verify(menus).families(player);
        verify(menus).controls(player);
        run();
        run("weapons");
        verify(lang).send(sender, "usage.player");
        verify(lang).send(sender, "weapons.header");
    }

    @Test
    void theConsoleCannotUseWhatNeedsAPlayer() {
        when(sender.hasPermission(startsWith("rpgcombat.admin"))).thenReturn(true);
        run("inspect");
        verify(lang).send(sender, "general.player_only");
    }
}
