---
name: antislop-ui
description: "UI and visual skill for antislop. Use when building or editing any interface: color, layout, components, motion, and page performance. Load with the core."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# antislop-ui (Mycelial Mind - modo `during`)

Sub-skill visual y de interfaz de `antislop`. La guía completa upstream está en [references/upstream.md](references/upstream.md). Referencias incluidas: [references/CORE-WEB-VITALS.md](references/CORE-WEB-VITALS.md) y [references/WEB-BASELINE.md](references/WEB-BASELINE.md). Carga siempre junto con [antislop](../antislop/SKILL.md).

## Dirección obligatoria (`DESIGN.md`)
Antes de crear o editar cualquier pantalla (`client/screen/`, `client/hud/` o HTML/CSS/JS de estudios), lee [DESIGN.md](../../../DESIGN.md) (`Dial: ENERGY 2 / RHYTHM 2 / MOTION 1`):
- **Paleta:** `--surface-base: #0B1117`, `--surface-elevated: #111B24`, `--text-primary: #F2EFE9`, `--accent-cyan: #72EFDD`, `--border-focus: #FFD166`.
- **Layout:** un foco principal por pantalla separado con `1px` hairlines, sin cajas bordeadas anidadas ni gradientes azul-morado genéricos.
- **Estado accesible:** nunca comunicar selección o estado solo con color; añade barra estructural o marcador textual (`[x]`/`[ ]`).
- **Movimiento:** transiciones puntuales respetando `MycelialClientConfig.isReducedUiMotion()` y `@media (prefers-reduced-motion: reduce)`.

## Integración CodeMode (Mycelial Mind)
- Recurso MCP: `mycelial://skills/antislop-ui`
- Verificación DoD: `await call_tool("run_skill_dod", {"skill_name": "antislop-ui", "dry_run": False})`
