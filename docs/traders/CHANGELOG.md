# RPGRoll-Traders — Historial de cambios

Una sección por versión, desde la 1.0.1. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.0.3 (sin publicar)

- Con RPGRoll-Cooking (0.8.1 o posterior), los encargos pueden pedir sus platos y cultivos: `item: rpgcooking:tomato_soup` en `COOK` y
  `DELIVERY`, `crop: rpgcooking:tomato` en `FARM`. Hay tres plantillas nuevas, `huerto` en el tablero del campo y `carta` y `a_la_mesa`
  en el de la cocina. Sin Cooking no salen.
- Un plato de Cooking vale con cualquier calidad, también al venderlo a un comerciante, pero no pasado ni empezado.
- Si editaste `contracts.yml`, el tuyo no se toca y el nuevo queda en `plugins/RPGRoll-Traders/.rpgroll/actualizaciones/`.
- `integrations.yml`: `RPGRoll-Cooking`, para apagarlo.

## 1.0.2 (2026-12-23)

- El mercader del vacío pide más por sus dos rarezas: la pluma de fénix pasa de 25 a 60 monedas del vacío y el orbe antiguo, de
  25 a 120. En cada visita se juntan 42 como mucho, así que piden dos y tres visitas. Siguen siendo una vez por jugador. Al
  actualizar cambian solos en los archivos que no hayas editado; si editaste alguno, el tuyo no se toca y el nuevo queda en
  `plugins/RPGRoll-Traders/.rpgroll/actualizaciones/trades/`.

## 1.0.1 (2026-12-23)

- Los nombres de la herrera, el armero, el contrabandista y el mercader de las profundidades pasan de gris a blanco: de día
  casi no se leían sobre su placa. Al actualizar cambian solos en los archivos que no hayas editado. Si editaste alguno, el
  tuyo no se toca y el nuevo queda en `plugins/RPGRoll-Traders/.rpgroll/actualizaciones/traders/`; también puedes cambiar el
  nombre con `/rpgtraders edit <id>`.
