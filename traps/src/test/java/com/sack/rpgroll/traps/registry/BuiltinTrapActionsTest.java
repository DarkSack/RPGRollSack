package com.sack.rpgroll.traps.registry;

import com.sack.rpgroll.traps.core.TrapAction;
import com.sack.rpgroll.traps.listener.TrapKillListener;

import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BuiltinTrapActionsTest {

    @Test
    void onTopIsTheTopFaceOfTheBlock() {
        assertTrue(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 65.0, -4.5));
        assertTrue(BuiltinTrapActions.onTop(10, 64, -5, 10.0, 65.5, -5.0));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 65.6, -4.5));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 64.9, -4.5));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 9.9, 65.0, -4.5));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 65.0, -3.9));
    }

    /** EntityDeathEvent salta dentro de damage(): sin la marca puesta antes, el golpe mortal no da experiencia. */
    @Test
    void xpCreditMarksBeforeDamage() {
        LivingEntity mob = mock(LivingEntity.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(mob.getPersistentDataContainer()).thenReturn(pdc);
        TrapActionContext ctx = new TrapActionContext(null, null, mob, null, null, "test");

        BuiltinTrapActions.hurt(ctx, new TrapAction("DAMAGE", Map.of("credit", "xp")), mob, 4, true);

        InOrder order = inOrder(pdc, mob);
        order.verify(pdc).set(eq(TrapKillListener.XP_CREDIT), eq(PersistentDataType.LONG), anyLong());
        order.verify(mob).damage(4.0);
    }
}
