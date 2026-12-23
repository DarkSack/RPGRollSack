package com.sack.rpgroll.mobs.attack;

import java.util.List;

/** Los ataques de una criatura y el descanso entre uno y otro. */
public record AttackSet(long everyMillis, List<AttackDefinition> list) {

    public static final AttackSet EMPTY = new AttackSet(0, List.of());

    public AttackSet {
        list = List.copyOf(list);
    }

    public boolean isEmpty() {
        return list.isEmpty();
    }

}
