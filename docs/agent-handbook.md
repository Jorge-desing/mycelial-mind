# Manual Operativo de Agentes (`Mycelial Mind`)

Referencia detallada bajo demanda extraída de `AGENTS.md` para mantener el contexto fijo ligero sin perder ninguna regla operativa.

## 1. Conexión MCP y Fallback Gradle
- **Conexión en clientes MCP:** `mycelial-mind-dev` se declara en `.mcp.json` (raíz), Antigravity (`~/.gemini/config/mcp_config.json`) y Codex (`~/.codex/config.toml`) vía `stdio` con `scripts/mcp/.venv/Scripts/python.exe` → `scripts/mcp/server.py`. Cada cliente levanta su propia instancia (`instance_id`/`instance_pid` en `get_bridge_health()`); no lances `run_gradle_task`/`run_verify_mod` en paralelo entre clientes. Detalle en `scripts/mcp/README.md` y `.agents/skills/mycelial-codemode/SKILL.md`.
- **Fallback directo por consola** desde la raíz del workspace (`c:\Users\Alex\Documents\Mod Minecraft`) **únicamente** cuando `mycelial-mind-dev` no esté disponible o al depurar `scripts/mcp/server.py`:
  - **Compilar proyecto:** `.\gradlew.bat build`
  - **Ejecutar GameTests (servidor de pruebas):** `.\gradlew.bat runGameTestServer`
  - **Lanzar cliente de desarrollo:** `.\gradlew.bat runClient`
  - **Lanzar servidor dedicado:** `.\gradlew.bat runServer`
  - **Generar datos (`datagen`):** `.\gradlew.bat runData`

## 2. Mantenimiento de la referencia y la bitácora
- Actualiza la sección pertinente en `docs/project-context/` (`01-identidad.md`–`04-estado.md`) cuando cambien versiones, arquitectura, contenido registrado (entidades, bloques, ítems, rasgos, paquetes de red o biomas) o brechas conocidas (por ejemplo, al reemplazar recursos provisionales en `ClientSetup.java`).
- Registra decisiones y verificaciones de cada hito en `MEMORY.md`, siguiendo `.agents/rules/memory-protocol.md`. Mantén `AGENTS.md` reservado para el índice núcleo y rutas de entrada.

## 3. Higiene del Repositorio y Gestión de Archivos (Obligatorio)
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
