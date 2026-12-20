package com.sack.rpgroll.traders.model;

import java.util.List;

/** Una pregunta que se le puede hacer a un comerciante y sus respuestas; contesta una al azar. */
public record TalkDef(String ask, List<String> say) {

    public TalkDef {
        say = List.copyOf(say);
    }
}
