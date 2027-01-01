# Mycelial Mind — Instrucciones del proyecto

## 0. Protocolo obligatorio de sesión (`MEMORY.md`)
1. **Al iniciar:** consulta `mycelial://memory/summary` + `mycelial://memory/tail` (o `get_memory_tail(include_summary=True)`). No cargues toda la bitácora.
2. **Al cerrar con cambios/hallazgos:** anexa (`Append=true`) una entrada fechada en `MEMORY.md` (`## 4. Bitácora Reciente`) con verificaciones y skills revisadas/actualizadas.
3. **Append-only:** no edites ni borres entradas recientes (compactar `## 3` solo si `needs_compaction=True`). Detalle en [.agents/rules/memory-protocol.md](.agents/rules/memory-protocol.md).

## 1–4. Contexto bajo demanda
`Mycelial Mind` (`mod_id = mycelialmind`, `com.alex.mycelialmind`, Minecraft `1.21.1`, NeoForge, Java `21`; ver `gradle.properties`). Lee solo la sección necesaria en [docs/project-context.md](docs/project-context.md):
- [01-identidad.md](docs/project-context/01-identidad.md): identidad, versiones y localización.
- [02-arquitectura.md](docs/project-context/02-arquitectura.md): concepto, arquitectura y subsistemas.
- [03-inventario.md](docs/project-context/03-inventario.md): bloques, ítems, entidades, worldgen y audio.
- [04-estado.md](docs/project-context/04-estado.md): estado, renderizado y brechas conocidas.

## 5. CodeMode (`mycelial-mind-dev`) y Reglas Obligatorias
Toda auditoría de suites, exploración de registros/IA/activos y control automatizado de Minecraft/NeoForge debe ejecutarse mediante FastMCP `CodeMode` (`search`, `get_schema`, `execute`), usando consola directa solo como fallback ([docs/agent-handbook.md](docs/agent-handbook.md)).

- **CodeMode-first:** [.agents/rules/codemode-first.md](.agents/rules/codemode-first.md) y [.agents/skills/mycelial-codemode/SKILL.md](.agents/skills/mycelial-codemode/SKILL.md).
- **Higiene del repositorio y datagen:** [docs/agent-handbook.md](docs/agent-handbook.md) (§3: `.agent-tmp/`, control de tests, cero edición manual en `src/generated/`).
- **Mantenimiento obligatorio de skills:** [.agents/rules/skills-maintenance.md](.agents/rules/skills-maintenance.md).
- **Puerta de cierre Git (`deslop` + commit + push + CI + merge):** [.agents/rules/git-auto-commit.md](.agents/rules/git-auto-commit.md). Ninguna tarea con cambios propios verificados puede cerrar sin commit ni push a `origin` (salvo instrucción explícita o bloqueo real).
- **Objetivo del mod e iniciativa inédita:** [.agents/rules/mod-vision-and-originality.md](.agents/rules/mod-vision-and-originality.md).
- **Mixins, DataGen y NeoForge Anti-Slop:** [.agents/rules/mixins-and-datagen.md](.agents/rules/mixins-and-datagen.md) y [.agents/rules/neoforge-anti-slop.md](.agents/rules/neoforge-anti-slop.md).
- **Antislop (`during`) para UI, copy y comentarios:** [.agents/rules/antislop-during.md](.agents/rules/antislop-during.md), [.antislop/settings.json](.antislop/settings.json) y [DESIGN.md](DESIGN.md).

## 6. Enrutamiento Automático de Skills (`24/24`)

| Skill | Dominio / Rutas clave | Herramienta CodeMode principal |
| --- | --- | --- |
| `neoforge-modding` | `registry/`, `network/`, `block/`, `item/`, `entity/`, `mixin/`, `datagen/` | `run_modding_dod` |
| `minecraft-world-generation` | `world/`, `MycelialDatapackProvider`, `scripts/build_structures.py` | `run_worldgen_dod` |
| `minecraft-commands-scripting` | `command/MycelialCommands`, `scripts/rcon_verify.py` | `run_commands_dod` |
| `minecraft-testing` | `src/test/java/**`, `src/jmh/java/**` (JUnit, ArchUnit, Pitest, JMH) | `run_testing_dod` |
| `neoforge-gametest` | `src/main/java/com/alex/mycelialmind/test/**` (`@GameTest`) | `list_gametests` |
| `minecraft-imagegen` | `mycelialmind_logo.png`, `docs/media/v2.5.0/`, banners/look-dev | `run_imagegen_dod` |
| `mycelial-texture-studio` | `scripts/texture_studio/**`, `assets/mycelialmind/textures/**` | `run_texture_studio` |
| `mycelial-model-studio` | `scripts/model_studio/**`, `client/model/**`, `assets/.../models/**` | `run_model_studio` |
| `mycelial-particle-studio` | `scripts/particle_studio/**`, `client/particle/**`, `assets/.../particles/**` | `run_particle_studio` |
| `mycelial-sound-studio` | `scripts/sound_studio/**`, `assets/.../sounds/**`, `sounds.json` | `run_sound_studio` |
| `mycelial-ai-hive` | `hive/**`, `colony/**`, `entity/ai/**` (`HiveBrain`) | `get_hive_ai_overview` |
| `mycelial-hyphal-physics` | `HyphalVerletRope`, `HyphalPhysics`, `HyphalMorphology`, `HyphalVeinEntity` | `run_skill_dod` |
| `mycelial-diagnostics` | `artifacts/diagnostics/**`, `Invoke-Jfr.ps1`, `Invoke-McPilot.ps1` | `diagnose_symptom` |
| `mycelial-codemode` | `scripts/mcp/**`, `.agents/skills/mycelial-codemode/**` | `audit_codemode_sync` |
| `clean-slop` | `config/pmd/**`, `rewrite.yml`, `/clean-slop` | `run_clean_slop_check` |
| `deslop` | `scripts/deslop_check.py`, `scripts/antigravity_deslop_hook.py` | `run_deslop_check` |
| `blockbench-mcp` | `.mcp.json`, `.agents/skills/blockbench-mcp/`, modelos Blockbench | `audit_mod_assets`, `get_uv_manifest` |
| `antislop` | `.antislop/settings.json`, `DESIGN.md`, UI/copy/comentarios (`during`) | `run_skill_dod` |
| `antislop-ui` | `client/screen/`, `client/hud/`, estudios web/HTML/CSS | `run_skill_dod` |
| `antislop-copywriting` | `lang/*.json`, `docs/**/*.md`, `README.md` | `run_deslop_check` |
| `antislop-code` | Higiene de comentarios de código | `run_deslop_check` |
| `antislop-human` | Contraste WCAG, teclado, foco y accesibilidad | `run_skill_dod` |
| `antislop-layoutmobile` | Reflow responsive, grids y tap targets | `run_skill_dod` |
| `antislop-pixel` | Reproducción UI 1:1 y specs desde capturas | `run_skill_dod` |
