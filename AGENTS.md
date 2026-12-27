# Mycelial Mind — Instrucciones del proyecto

## 0. Protocolo obligatorio de sesión (`MEMORY.md`)

1. **Antes de planificar, responder sobre el estado del proyecto o editar:** consulta primero `mycelial://memory/summary` + `mycelial://memory/tail` (o vía CodeMode `get_memory_tail(include_summary=True)` / `search_memory(query)`), o lee de forma acotada la cabecera (`## 1`–`## 2`) y el final de `MEMORY.md`. **No cargues toda la bitácora si no es necesario.**
2. **Antes de cerrar una sesión con cambios, decisiones, pruebas o hallazgos relevantes:** anexa una entrada fechada siguiendo el formato compacto de `MEMORY.md` en `## 4. Bitácora Reciente`. Registra las verificaciones y qué skills cambiaste o comprobaste que no requerían cambios (ver §8).
3. **Solo anexión diario (`append-only`) + compactación controlada:** en sesiones ordinarias no edites, sobrescribas, reordenes ni borres entradas recientes (usa `Append=true`). Solo se permite compactar el historial antiguo en `## 3` cuando `MEMORY.md` supere `800` líneas o `150 KB` (`needs_compaction=True`) o por petición explícita del usuario (el historial literal queda en Git). Ver [.agents/rules/memory-protocol.md](.agents/rules/memory-protocol.md).

## 1–4. Contexto bajo demanda

Mycelial Mind (`mod_id = mycelialmind`, paquete `com.alex.mycelialmind`) es un mod para Minecraft 1.21.1, NeoForge y Java 21. Confirma las versiones exactas en `gradle.properties`.

Lee solo la sección pertinente de [docs/project-context.md](docs/project-context.md):
- §1: identidad, versiones y localización.
- §2: concepto, arquitectura y subsistemas.
- §3: inventario de bloques, ítems, entidades y generación del mundo.
- §4: estado, renderizado y brechas conocidas.

---

## 5. Comandos de Compilación, Verificación y Control del Mod/Juego con `CodeMode`
**Política obligatoria de auditoría y operación con FastMCP `CodeMode`:** Queda establecido que **toda auditoría de suites, exploración de registros/IA/activos y control automatizado del mod/juego debe ejecutarse a través del servidor MCP `mycelial-mind-dev`** (`scripts/mcp/server.py`, FastMCP `CodeMode`: `search`, `get_schema`, `execute`) en lugar de invocar manualmente por consola cada script por separado (`run_gradle_task`, `run_verify_mod`, `run_deslop_check`, `run_model_studio`, `run_texture_studio`, `run_particle_studio`, `run_sound_studio`, `validate_skills`, `check_visual_regression`, `check_structure_visual_regression`, `rcon_command` `/mycelial ...`, `run_rcon_verify_suite`, `mcpilot_command`, `run_jfr`, `read_diagnostic_logs`, `get_hive_ai_overview`, `audit_mod_assets`, `list_gametests`, `list_unit_tests`, `get_latest_junit_report`, `get_latest_pitest_report`). Ver `.agents/rules/codemode-first.md` y la guía completa `.agents/skills/mycelial-codemode/SKILL.md`.
- **Conexión en clientes MCP:** el servidor se declara en `.mcp.json` (raíz), Antigravity (`~/.gemini/config/mcp_config.json`) y Codex (`~/.codex/config.toml`) vía `stdio` con `scripts/mcp/.venv/Scripts/python.exe` → `scripts/mcp/server.py`. Cada cliente levanta su propia instancia (`instance_id`/`instance_pid` en `get_bridge_health()`); no lances `run_gradle_task`/`run_verify_mod` en paralelo entre clientes. Detalle en `scripts/mcp/README.md` y `.agents/skills/mycelial-codemode/SKILL.md`.

Fallback directo por consola desde la raíz del workspace (`c:\Users\Alex\Documents\Mod Minecraft`) únicamente cuando `mycelial-mind-dev` no esté disponible o al depurar `scripts/mcp/server.py`:
- **Compilar proyecto:** `.\gradlew.bat build`
- **Ejecutar GameTests (servidor de pruebas):** `.\gradlew.bat runGameTestServer`
- **Lanzar cliente de desarrollo:** `.\gradlew.bat runClient`
- **Lanzar servidor dedicado:** `.\gradlew.bat runServer`
- **Generar datos (`datagen`):** `.\gradlew.bat runData`

---

## 6. Mantenimiento de la referencia y la bitácora

- Actualiza la sección pertinente de `docs/project-context.md` cuando cambien versiones, arquitectura, contenido registrado (entidades, bloques, ítems, rasgos, paquetes de red o biomas) o brechas conocidas (por ejemplo, al reemplazar recursos provisionales en `ClientSetup.java`).
- Registra decisiones y verificaciones de cada hito en `MEMORY.md`, siguiendo §0. Mantén este archivo reservado para reglas y rutas de entrada.

---

## 7. Higiene del Repositorio y Gestión de Archivos (Obligatorio)

Para evitar la acumulación de archivos obsoletos, código muerto o basura de pruebas, cumple estrictamente estas reglas en cada tarea:

1. **Zona Temporal Aislada (`.agent-tmp/`):**
   - Nunca crees scripts de Python, bash, logs, JSONs de prueba o notas temporales en la raíz del proyecto ni dentro de `src/`.
   - Si necesitas generar un script o archivo temporal para depurar o verificar datos, guárdalo exclusivamente en `.agent-tmp/` (asegúrate de que esté en `.gitignore`) y elimínalo antes de finalizar la tarea.

2. **Control de Tests y GameTests (`src/test` y `src/gametest`):**
   - Antes de crear una clase de prueba nueva, revisa las existentes para ampliar la que corresponda al módulo.
   - Si refactorizas, renombras o eliminas una clase/método en `src/main`, **debes actualizar o borrar inmediatamente** sus tests asociados para no dejar tests rotos ni huérfanos.

3. **Artifacts y Planes de Trabajo (Antigravity):**
   - No generes múltiples *Artifacts* de planificación para una misma funcionalidad; actualiza y sobrescribe el documento activo.
   - Al completar una implementación, marca el *Artifact* como finalizado o limpia los borradores intermedios que ya no aporten valor.

4. **Recursos y Datagen (`src/generated` vs `src/main/resources`):**
   - No edites a mano ni dupliques JSONs dentro de `src/generated/resources` si pertenecen al pipeline de *Data Generation* de NeoForge; modifica el *DataProvider* en Java y limpia archivos residuales de bloques/ítems eliminados.

5. **Autolimpieza Pre-Entrega:**
   - Antes de dar por terminada tu respuesta, ejecuta una revisión rápida de los archivos creados o modificados (`git status`) y elimina cualquier archivo auxiliar, clase vacía o importación sin usar que haya quedado como residuo.

## 8. Mantenimiento obligatorio de skills al cerrar cada pasada

- Al terminar toda sesión o pasada con cambios, pruebas, decisiones o hallazgos relevantes, revisa si alguna skill aplicable al trabajo realizado necesita actualizarse. Esta revisión es obligatoria aunque la skill no se haya mencionado, invocado ni utilizado durante la sesión, o aunque solo se haya trabajado sobre el tema que cubre.
- Actualiza antes de finalizar cada skill del proyecto cuyo contenido, instrucciones, referencias, comandos o limitaciones hayan quedado afectados o desactualizados. Basa los cambios en el estado comprobado del proyecto y conserva el alcance de cada skill; no edites skills que no requieran cambios.
- Realiza esta revisión también en chats ya iniciados desde la siguiente pasada en que se conozca esta regla, y en todos los chats futuros. Una sesión que no haya recargado estas instrucciones debe hacerlo para conocer la regla.
- Registra en la entrada final de `MEMORY.md` qué skills se actualizaron o que se revisó su pertinencia y no requerían cambios. Valida las skills modificadas mediante CodeMode cuando esté disponible, conforme a la política del proyecto.

## 9. Revisión, commit, push y merge obligatorios

- **Puerta de cierre obligatoria:** **Ninguna tarea o pasada con cambios propios verificados puede finalizar con trabajo propio sin commitear o sin pushear a `origin`**. Queda prohibido cerrar diciendo *"pendiente commit y push"* o delegar el commit/push al usuario, salvo instrucción explícita del usuario o bloqueo real documentado (fallo de compilación/pruebas/CI, falta de permisos/remoto o conflicto).
- Para cada sesión o pasada significativa, revisa todo el diff y los archivos nuevos propios, corrige los problemas encontrados y realiza las verificaciones pertinentes; no dejes cambios propios sin revisar.
- Antes de cada push, actualiza las referencias remotas, revisa en GitHub los checks requeridos del SHA de la rama de destino y espera los pendientes. Si no hay ejecución para ese SHA por filtros, revisa la última aplicable e indica expresamente esa limitación. Investiga y corrige los fallos y ejecuta en local los controles de CI aplicables sobre los cambios preparados antes de subirlos; no subas cambios ordinarios con checks previos rojos, pendientes o sin evidencia suficiente. Si GitHub necesita un push para comprobar la reparación, se permite únicamente un commit de reparación acotado y validado localmente; supervisa ese SHA y deja los demás cambios pendientes hasta que los controles requeridos estén en verde. Sigue `.agents/rules/git-auto-commit.md`.
- Haz commit descriptivo y push de los cambios propios a `origin`, comprobando su publicación. Antes de cada `git commit`, ejecuta `.agents/skills/deslop/SKILL.md` (`run_deslop_check` / `task deslop:check`) sobre el diff propio contra `main`. Conserva los cambios ajenos y evita commits vacíos.
- Tras cada push, espera y revisa los checks y workflows de GitHub correspondientes al commit exacto. Si fallan, inspecciona los logs, corrige la causa, valida, sube el arreglo y repite hasta que los checks requeridos estén en verde. Antes de publicar una versión o integrar cambios, comprueba que los checks requeridos del commit que se va a publicar o integrar hayan terminado correctamente; si están pendientes, fallan o existe un bloqueo externo, no declares la publicación lista e informa el estado y el bloqueo exactos. Sigue `.agents/rules/git-auto-commit.md`.
- Integra toda rama creada para la tarea en su rama de destino y sincroniza siempre los cambios del PR: antes del merge actualiza la rama del PR con `origin/<destino>`, resuelve conflictos, revisa el diff final, comprueba los checks requeridos y haz merge; inmediatamente después del merge (o si el checkout local quedó detrás de `origin/<destino>`), sincroniza siempre la copia local de la rama de destino en el workspace principal (`git fetch origin` + `--ff-only`, resguardando y reaplicando cambios locales propios/ajenos y entradas *append-only* de `MEMORY.md` sin perder ni las del PR ni las locales), y confirma que el commit integrado y su CI en destino terminaron en verde antes de limpiar worktrees/ramas temporales. Sigue `.agents/rules/git-auto-commit.md`.
- Respeta instrucciones explícitas del usuario. Si permisos, remoto, conflictos, checks o protección de rama impiden completar una operación, informa el bloqueo y los pasos pendientes sin declarar concluida la integración.

## 10. Regla de Diseño: Iniciativa Inédita y Diferenciación Única

- Conserva siempre el objetivo actual de *Mycelial Mind* (Mente Colmena adaptativa por dimensión, red sináptica, homeostasis dimensional, simbiosis y contraofensiva biotecnológica) y exige en todo nuevo cambio de gameplay o contenido **una iniciativa inédita, única y que ningún otro mod tenga**.
- Rechaza fórmulas genéricas o repetidas (propagación pasiva convencional, escalados numéricos planos, copias de mecánicas de otros mods) y documenta explícitamente la unicidad e interacción emergente de cada propuesta nueva antes de implementarla (ver `.agents/rules/mod-vision-and-originality.md`).

## 11. Reglas Estrictas: Mixins y DataGen (NeoForge 1.21.1)

Ver `.agents/rules/mixins-and-datagen.md`. Reglas permanentes de obligatorio cumplimiento:
- **Integridad de IDs:** Nunca cambies los nombres de registro (`ResourceLocation`) de bloques, ítems, entidades o DataComponents durante una refactorización, ya que corrompe los mundos existentes.
- **Separación Cliente/Servidor:** Al limpiar imports o clases, nunca introduzcas referencias a paquetes `net.minecraft.client.*` dentro de clases comunes (`common`), para evitar crashes en servidores dedicados (`Dist.DEDICATED_SERVER`).
- **DataGen primero:** Si un JSON en `src/generated/resources` está obsoleto, no lo edites a mano; limpia la clase `DataProvider` correspondiente y solicita ejecutar `./gradlew runData`.
- **Mixins inmutables en firma:** Jamás alteres los parámetros, el orden de argumentos, `CallbackInfo` / `CallbackInfoReturnable` ni el tipo de retorno de métodos anotados con `@Inject` o similares.
- **Aislamiento de helpers en Mixins:** Todo método o campo auxiliar agregado dentro de una clase `@Mixin` debe llevar `@Unique` y no debe ser llamado desde fuera del propio Mixin (usa interfaces `Duck` o `@Accessor` si necesitas acceso externo).
- **Cero edición manual en `src/generated`:** Nunca edites ni borres archivos manualmente dentro de `src/generated/resources`. Toda limpieza de modelos, recetas, tags o traducciones generadas se hace modificando las clases de `DataProvider` y ejecutando `./gradlew runData`.
- **Validación completa:** Tras cualquier limpieza o refactorización, ejecuta `./gradlew classes` (o `compileJava`) antes de dar la tarea por terminada. Después de tocar Mixins o DataGen, verifica siempre con `./gradlew compileJava runData`.


---

## 12. Enrutamiento Automático de Skills (`15/15`)

Antes de planificar, editar o ejecutar checks en cualquiera de estas áreas, consulta la skill correspondiente (también reforzado por `.agents/rules/*-routing.md`, `.agents/hooks.json` y `route_skills(...)` en CodeMode):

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
| `mycelial-diagnostics` | `artifacts/diagnostics/**`, `Invoke-Jfr.ps1`, `Invoke-McPilot.ps1` | `diagnose_symptom` |
| `mycelial-codemode` | `scripts/mcp/**`, `.agents/skills/mycelial-codemode/**` | `audit_codemode_sync` |
| `clean-slop` | `config/pmd/**`, `rewrite.yml`, `/clean-slop` | `run_clean_slop_check` |
| `deslop` | `scripts/deslop_check.py`, `scripts/antigravity_deslop_hook.py` | `run_deslop_check` |
