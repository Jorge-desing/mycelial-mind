---
name: antislop
description: "Anti Slop: Rules for AI Coding Agents. Use when a task generates, edits, or reviews UI, web pages, user-facing copy, or code comments. Not for backend, data, infrastructure, or test-only work."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# antislop (Mycelial Mind - modo `during`)

Reglas Anti Slop (`miqdadbadjuber/anti-slop`) vendoreadas para este proyecto. La especificación completa upstream está en [references/upstream.md](references/upstream.md).

## Activación y modo
- **Modo del proyecto:** `during`, fijado en [.antislop/settings.json](../../../.antislop/settings.json) y [.agents/rules/antislop-during.md](../../rules/antislop-during.md) (alineado con `%APPDATA%\antislop\settings.json`).
- **Activación condicional:** úsala únicamente al generar, editar o revisar UI (`client/screen/`, `client/hud/`, estudios web/HTML/CSS/JS, `DESIGN.md`), copy visible (`lang/*.json`, `docs/**/*.md`, `README.md`) o comentarios de código. No la cargues para backend, datos, infraestructura o pruebas puras.
- **Anuncio único:** cuando se active en una tarea aplicable, escribe una sola vez: `antislop active: during (project preference).`
- **Dirección visual:** lee primero [DESIGN.md](../../../DESIGN.md) (`Dial: ENERGY 2 / RHYTHM 2 / MOTION 1`), identidad **Laboratorio Bio-Sináptico Abisal**.

## Sub-skills locales
Carga siempre este núcleo junto con la sub-skill de la superficie afectada:
- UI y visual: [antislop-ui](../antislop-ui/SKILL.md)
- Copy y texto: [antislop-copywriting](../antislop-copywriting/SKILL.md)
- Comentarios de código: [antislop-code](../antislop-code/SKILL.md)
- Accesibilidad y contraste: [antislop-human](../antislop-human/SKILL.md)
- Layout adaptable: [antislop-layoutmobile](../antislop-layoutmobile/SKILL.md)
- Reproducción pixel 1:1: [antislop-pixel](../antislop-pixel/SKILL.md)

## Resumen operativo (modo `during`)
1. Aplica el test de propósito antes de añadir cualquier color, borde, sombra, icono, animación o párrafo.
2. Respeta los tokens de color, contraste WCAG y movimiento reducido de `DESIGN.md` (`reducedUiMotion` / `prefers-reduced-motion: reduce`).
3. Evita prohibiciones duras (`R-01`..`R-40`), incluyendo `R-02` (sin guiones largos em-dash en copy/docs), `R-16` (sin vocabulario vacío de IA) y `R-36`/`R-38` (sin datos ni citas inventadas).
4. Consulta [references/upstream.md](references/upstream.md) para el catálogo completo de reglas y el Delivery Gate.

## Integración CodeMode y Delivery Gate (Mycelial Mind)
- Recurso MCP: `mycelial://skills/antislop`
- Verificación DoD: `await call_tool("run_skill_dod", {"skill_name": "antislop", "dry_run": False})`
- **Delivery Gate obligatorio por sesion (incluye backend, datos y tests):** `python scripts/antislop_delivery_gate.py --base origin/main` (o `task antislop:gate` / `task antislop:gate:staged`). Emite reporte `PASS/FAIL` (`Full` para UI nueva/rediseño, `Scoped` con bloques N/A para el resto) y sella el hash del diff en `<artifactDirectoryPath>/scratch/.antislop_gate.json` (o `.agent-tmp/antislop_gate.json`). Exigido por hooks de Antigravity, `.githooks/pre-commit` y CI (`verify.yml`).
- Para comprobaciones automáticas del diff sobre `lang/`, `docs/` y comentarios: `await call_tool("run_deslop_check", {"base_ref": "origin/main"})`
