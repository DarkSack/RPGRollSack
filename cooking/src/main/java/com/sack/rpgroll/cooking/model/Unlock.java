package com.sack.rpgroll.cooking.model;

/**
 * Lo que pide una receta para poder cocinarla; hace falta todo lo que diga. Probar el plato o leer su página la abre igual.
 *
 * @param level     0 si no lo pide
 * @param challenge id del desafío, o null
 * @param dish      id del plato que hay que haber cocinado antes, o null
 */
public record Unlock(int level, String challenge, String dish) {
}
