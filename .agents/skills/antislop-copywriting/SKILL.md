---
name: antislop-copywriting
description: "Copy and text skill for antislop. Use when writing or editing prose: headlines, tone, CTAs, and anti-AI-writing patterns. Load with the core."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# antislop-copywriting (Mycelial Mind - modo `during`)

Sub-skill de copy y texto de `antislop`. La guía completa upstream (patrones Antes/Después y checklist) está en [references/upstream.md](references/upstream.md). Carga siempre junto con [antislop](../antislop/SKILL.md).

## Reglas clave en Mycelial Mind
- **Superficies:** `src/main/resources/assets/mycelialmind/lang/*.json`, `docs/**/*.md`, `README.md`, descripciones y subtítulos visibles al jugador.
- **Sin datos inventados (`R-17`, `R-36`, `R-38`):** no inventes métricas, nombres, fechas ni citas. Usa únicamente hechos verificados en el código o entregados por el usuario.
- **Prohibiciones duras:** elimina guiones largos em-dash (`R-02`, verificado también por `deslop_check.py`), vocabulario vacío de IA (`R-16`: *unlock, elevate, empower, delve, showcase, seamless, cutting-edge, robust, revolutionary*) y relleno decorativo (`R-36`).
- **Voz diegética y concisa:** mantén la terminología propia de Mycelial Mind sin esterilizar la voz (`R-37`).

## Integración CodeMode (Mycelial Mind)
- Recurso MCP: `mycelial://skills/antislop-copywriting`
- Verificación DoD: `await call_tool("run_skill_dod", {"skill_name": "antislop-copywriting", "dry_run": False})`
- Puerta automática en diff (`R-02`, `R-16`, `R-36`): `await call_tool("run_deslop_check", {"base_ref": "origin/main"})`
