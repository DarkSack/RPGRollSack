# RPGRoll Utilities — Balance

Estado: valores iniciales propuestos (Fase 0). Todos se configuran. Se ajustan con datos de Sackito en
la fase 14.

## 1. Energía (RE)

| Nivel | Capacidad de referencia | Transferencia de referencia |
|---|---:|---:|
| T1 | 10 000 RE | 100 RE/t |
| T2 | 100 000 RE | 500 RE/t |
| T3 | 1 000 000 RE | 2 000 RE/t |
| T4 | 10 000 000 RE | 10 000 RE/t |
| T5 | 100 000 000 RE | 50 000 RE/t |

Generadores iniciales (propuesta, RE por tick de funcionamiento):
- Carbón: 20 RE/t, 1600 ticks por carbón (32 000 RE por pieza).
- Solar: 4 RE/t de día, con cielo despejado.
- Lunar: 2 RE/t de noche.
- Lava: 40 RE/t, 1000 mB → 20 000 RE.
- Biomasa: 10 RE/t.

Regla: ninguna fuente renovable sin coste (solar, eólica, hidráulica) puede superar a una de
combustible del mismo nivel.

**Valores de la 0.2.0 (`energy.yml`, fase 2).** No cambió ningún valor de la propuesta; se fijaron los que faltaban:
- T1–T3 como en la tabla. Las baterías y los búferes de los generadores y de la estación usan la capacidad de su
  nivel; los cables, su transferencia.
- Carbón: 20 RE/t, 1600 ticks por carbón o carbón vegetal y 16 000 por bloque de carbón.
- Solar: 4 RE/t de día (0–12 000), con luz de cielo 15 encima y sin tormenta.
- Lava: 40 RE/t; un cubo da 20 000 RE (500 ticks) y devuelve el cubo vacío. Los mB llegarán con `core_fluids`.
- Biomasa: 10 RE/t, 200 ticks por ítem de la lista `biomass.items`.
- Red: reparte cada 10 ticks (`network.interval-ticks`) y sin pérdida (`network.loss-percent: 0`).
- Compresión: x1 = 9 bloques y cada nivel, 9 del anterior (x5 = 59 049). Descomprimir devuelve exactamente 9.

## 2. Consumo de máquinas

Fórmula base: `consumo_por_tick × duración_ticks = energía_por_operación`.
- Trituradora T2: 20 RE/t × 100 t = 2000 RE por mineral.
- Horno eléctrico: 10 RE/t × 100 t.

Mejoras (por unidad, con rendimientos decrecientes `efecto_n = efecto × 0.8^(n-1)`):

| Mejora | Efecto | Penalización |
|---|---|---|
| Velocidad | −25 % de duración | +40 % de consumo por tick |
| Eficiencia | −15 % de energía por operación | — |
| Capacidad | +50 % de búfer de energía | — |
| Paralelo | +1 operación simultánea (máx. 4) | consumo × operaciones |

Topes duros: duración mínima de 5 ticks, ningún multiplicador de producción por encima de ×4 y ninguna
eficiencia por debajo del 25 % del consumo base.

## 3. Procesamiento de minerales (economía de materiales)

| Ruta | Rendimiento por mineral bruto | Nivel |
|---|---|---|
| Horno vanilla | 1 lingote | — |
| Trituradora | 2 polvos → 2 lingotes | T2 |
| Lavadora + trituradora | 2,5 de media | T3 |
| Enriquecedora + purificadora | 3 | T4 |

Fortuna y procesamiento no se multiplican entre sí más allá de un tope (`max_yield_per_raw`, 4 por defecto).

## 4. Discos de almacenamiento

| Disco | Bytes | Tipos máx. |
|---|---:|---:|
| 1K | 1 024 | 63 |
| 4K | 4 096 | 63 |
| 16K | 16 384 | 63 |
| 64K | 65 536 | 63 |
| 256K | 262 144 | 63 |
| 1M | 1 048 576 | 63 |
| 4M | 4 194 304 | 63 |
| 16M | 16 777 216 | 63 |

Un ítem ocupa 1 byte por cada 8 unidades. Cada tipo cuesta 8 bytes de cabecera. Es configurable.

## 5. Transmutación (RV)

- RV es una unidad contable, no energía.
- Valor base: definido a mano para las materias primas.
- Valor derivado: la suma de las entradas de la receta más barata, multiplicada por 0,95. Así fabricar
  nunca crea valor.
- Conversión: 10 % de impuesto por defecto, límite diario de 1024 unidades por material y jugador, y
  consumo extra de RE por operación.
- Excluido por defecto:
  - llaves de crates, objetos de pago y monedas premium;
  - ítems administrativos y objetos de misiones;
  - artefactos únicos y recompensas exclusivas;
  - ítems de otros plugins sin autorización (cualquier PDC ajeno) y objetos con metadatos especiales;
  - máquinas con inventario, discos con datos, baterías cargadas y contenedores de criaturas.

## 6. Perfiles

`casual`, `equilibrado` (por defecto), `dificil`, `tecnologico` y `rpg`. Cada perfil es un archivo de
overrides en `profiles/`. Al aplicarlo se muestra la diferencia y se pide confirmación. No pisa valores
editados a mano sin `--force`.

## 7. Informes de balance (fase 14)

- Máquinas con producción por hora en el percentil 99.
- Redes saturadas.
- Recetas con valor de salida mayor que el de entrada.
- Ciclos de RV.
- Jugadores con más dispositivos de lo normal.
