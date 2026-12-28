# Verificación de Mycelial Mind en Windows

Ejecuta los comandos desde la raíz del repositorio. Para los estudios ligeros necesitas uv y Go Task en `PATH`. uv usa Python 3.12.10 según `.python-version` y puede instalarlo si falta.

```powershell
uv sync --locked
task verify:assets
```

`task verify:assets` ejecuta los tests de modelos, texturas y partículas y comprueba los recursos versionados sin regenerarlos. También puedes ejecutar `powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/Verify-Assets.ps1`.

Si la caché predeterminada de uv no es accesible en Windows, define `$env:UV_CACHE_DIR = Join-Path $PWD '.tools/uv-cache'` antes de ejecutar los comandos. Si uv necesita los certificados de Windows, define `$env:UV_SYSTEM_CERTS = 'true'`.

## Verificación completa

Estas tareas usan el entorno local que ya requiere `scripts/Verify-Mod.ps1`: Java 21, Python con las dependencias de los estudios y FFmpeg. Si activaste el entorno virtual de uv, desactívalo primero para que PowerShell encuentre el Python con las dependencias de audio.

| Comando | Qué ejecuta |
| --- | --- |
| `task skills:check` | Valida las Open Agent Skills y su contrato anti-drift con `CodeMode`. |
| `task deslop:check` | Escanea el diff contra `origin/main` en busca de slop heurístico (modo aviso). |
| `task deslop:check:staged` | Escanea el diff staged en el índice Git en busca de slop heurístico (modo aviso). |
| `task mcp:check` | Audita estrictamente sincronía de tools, tags, recursos, caché y conteos de suites JUnit/GameTest/JMH/Studios. |
| `task mcp:sync` | Sincroniza automáticamente contadores y tablas de tags en `/mycelial-codemode` y `scripts/mcp/README.md`. |
| `task mcp:test` | Ejecuta `py_compile` y las suites unitarias del puente MCP `mycelial-mind-dev`. |
| `task hooks:install` | Activa los Git hooks opt-in de `.githooks/` (`git config core.hooksPath .githooks`). |
| `task hooks:uninstall` | Restaura `.git/hooks` desactivando `core.hooksPath` del repo. |
| `task hooks:status` | Muestra la configuración activa de `core.hooksPath`. |
| `task verify:quick` | Iteración rápida local: `spotlessApply` + `compileJava` (o `TEST=...` para JUnit puntual y/o `FILTER=...` para `@GameTest` filtrado). |
| `task verify:unit` | Ejecuta la suite headless JUnit 6 en modo offline (~3 s). |
| `task verify:gametest` | Ejecuta los `@GameTest` aislados (opcional `$env:FILTER='...'` → `-PgameTestFilter=...`). |
| `task verify:jmh` | Ejecuta benchmarks JMH (`TASK=runJmh` o `runVoxelJmh`). |
| `task verify` | Estudios de recursos (incl. Codex y MCP Bridge), compilación y GameTests (admite `-GameTestFilter`, `-IsolatedGameTests`, `-SkipStudios` y fallback automático de lock/TLS). |
| `task verify:server` | Verificación completa y escenarios en servidor dedicado mediante RCON. |
| `task verify:visual` | Verificación completa y comparaciones visuales de entidades y estructuras. Requiere una sesión gráfica de Windows. |
| `task clean:diagnostics` | Simula limpieza conservadora de sesiones `live-smoke-*` cerradas, `.log.gz` >7d y reportes antiguos (`--apply` vía `clean:diagnostics:apply`). |
| `task dist:package` | Genera `dist/mycelialmind-<ver>-mc1.21.1-neoforge/` + `.zip` y valida SHA-256 bit a bit (borrando paquetes `dist/` previos). |

Para agentes conectados al bridge del proyecto, `run_preflight_audit(mode="changed")` en CodeMode enruta automáticamente estudios/auditorías (y filtros JUnit/`@GameTest` opcionales) según `git status`; además disponen de `audit_codemode_sync`, `cleanup_diagnostics`, `package_dist` y `run_verify_mod` (con `game_test_filter`, `isolated_gametests` y `skip_studios`). Las capturas se comparan con las referencias del proyecto.

### Git hooks opt-in (`.githooks/`)

Con `task hooks:install`, `.githooks/pre-commit` y `.githooks/pre-push` delegan en `scripts/git_hook_runner.py`:

- **`pre-commit` (ligero, `<2 s`):** bloquea cualquier archivo staged bajo `.agent-tmp/`, ejecuta `py_compile` si se editan scripts Python de `scripts/mcp/` o hooks, ejecuta `spotlessCheck` si hay archivos `.java` en `src/{main,test}/java/`, y emite un aviso no bloqueante (`deslop`) si detecta posibles restos de slop en líneas añadidas del diff staged (`validate_agent_skills.py` y las suites MCP unitarias se delegan a GitHub Actions).
- **Hooks de ciclo de vida Antigravity (`.agents/hooks.json`):** `scripts/antigravity_deslop_hook.py` refuerza `deslop` automáticamente para agentes (`SessionStart` + `PostToolUse` sella el hash del diff revisado + `PreToolUse` bloquea `git commit` con cambios Java/Python/PowerShell si hay hallazgos o si el diff actual no fue revisado, salvo `--no-verify`).
- **`pre-push` (`<0.5 s`):** ejecuta `python scripts/mcp/codemode_sync.py --check` antes de publicar; la verificación estricta (`--strict`) y las pruebas unitarias completas del puente MCP se ejecutan en GitHub Actions (`Validate automation config`).
- En Windows, los hooks y `scripts/git_hook_runner.py` (`_run-venv-unittest` con `site.addsitedir`) resuelven el intérprete base registrado en `scripts/mcp/.venv/pyvenv.cfg` para evitar fallos `0xC0000142` / `_rust.pyd` de `venvlauncher.exe` bajo shells restringidos.

Si LWJGL o JNA no pueden extraer sus DLL en el directorio temporal predeterminado, configura uno escribible para esa sesión de PowerShell y vuelve a ejecutar la tarea visual.

```powershell
$verifyTemp = (New-Item -ItemType Directory -Force '.tools/verify-temp').FullName
$env:TEMP = $verifyTemp
$env:TMP = $verifyTemp
$env:JAVA_TOOL_OPTIONS = ('{0} -Djava.io.tmpdir="{1}" -Djna.tmpdir="{1}"' -f $env:JAVA_TOOL_OPTIONS, $verifyTemp).Trim()
task verify:visual
```

## GitHub Actions (optimizado para GitHub Free)

**Verify Mycelial Mind** (`.github/workflows/verify.yml`) se ejecuta en los pull requests a `main`, en los pushes a `main` y bajo demanda desde la pestaña **Actions** o mediante `gh`. Para ahorrar minutos del plan **GitHub Free** (2,000 min/mes en repositorios privados):

- Los jobs `automation-config` y `gradle` (el más pesado) corren en **`ubuntu-latest`** (consumo `1x` frente a `2x` de Windows); `assets` corre en `windows-latest` con `./scripts/Verify-Assets.ps1` (~30 s) para mantener paridad exacta de hashes SHA-256 de sprites generados en Windows.
- Se ignoran cambios puramente documentales o de memoria/skills (`paths-ignore` para `MEMORY.md`, `AGENTS.md`, `GEMINI.md`, `README.md`, `docs/**`, `.agents/**`).
- `concurrency` cancela automáticamente ejecuciones previas en el mismo PR cuando se sube un nuevo commit.
- El job `gradle` anula `org.gradle.jvmargs` con `-Xmx2G` para evitar `WINDOWS-ROOT` en Linux y retiene los artefactos durante 7 días.

**Asset checks** ejecuta las mismas pruebas que `task verify:assets`. **Build and GameTests** ejecuta JUnit, compila el mod y verifica que NeoForge informe que aprobó los GameTests requeridos. **Validate automation config** ejecuta `validate_agent_skills.py`, `codemode_sync.py --check`, `py_compile`, las suites unitarias Python (`scripts/mcp/` + `deslop`/`router`), `test_server.py --ci` y Renovate.

### Política recomendada: Local rápido vs GitHub Actions

| Tipo de prueba | En tu PC (día a día) | En GitHub Actions (`verify.yml`) |
| --- | --- | --- |
| Formato Java + test puntual (`TEST=` / `FILTER=`) | `task verify:quick` | `build` + `spotlessCheck` + 237 `@GameTest` |
| Assets de modelos, texturas y partículas | Opcional (`task verify:assets` si regeneras) | `Asset checks` (`Verify-Assets.ps1`) |
| Skills, hooks y puente MCP | `pre-commit` (`py_compile`/`spotlessCheck`) + `pre-push` (`codemode_sync --check`) | `Validate automation config` (suite completa + `test_server.py --ci`) |
| Smoke visual, RCON/MC Pilot, `codex_studio`, `sound_studio`, `structure_studio`, `runData`, PMD/CPD, Pitest, JMH | Ejecutar en local cuando toques esa área | No corren en CI |

En la página de la ejecución, **Artifacts → gradle-verification** contiene la salida de Gradle y los informes JUnit disponibles. Consulta los logs de **Asset checks** para los fallos de recursos. Las pruebas gráficas, RCON y los estudios de audio con CUDA se ejecutan localmente.

## Integración con GitHub CLI (`gh`) y Taskfile

Toda la operativa diaria con GitHub está disponible en `Taskfile.yml` mediante `scripts/Invoke-Gh.ps1` (funciona tanto si `gh` está en `PATH` como en `C:\Program Files\GitHub CLI\gh.exe`, sin requerir funciones de pago como branch protection en repos privados):

| Tarea | Qué ejecuta |
| --- | --- |
| `task gh:status` | Estado de autenticación, resumen del repo, PRs e issues abiertos. |
| `task gh:ci` | Lista las últimas 10 ejecuciones de GitHub Actions. |
| `task gh:ci:watch` | Sigue en vivo la ejecución más reciente hasta que termine. |
| `task gh:pr:list` | Lista los Pull Requests abiertos. |
| `task gh:issues` | Lista los issues abiertos. |
| `task gh:release:draft` | Lanza `.github/workflows/release.yml` creando una Release en modo borrador (`draft=true`). |

## Actualizaciones de dependencias (Renovate)

`renovate.json` configura Mend Renovate sin `automerge` y optimizado para ahorrar minutos en **GitHub Free**:

- **Cadencia y control de ruido:** programación semanal (`before 6am on Monday`, `America/Chihuahua`), `prHourlyLimit: 2`, `rebaseWhen: "conflicted"`, `minimumReleaseAge: "3 days"` y etiquetas automáticas (`dependencies` en PRs y Dependency Dashboard; `area:ci-automation` en PRs de CI).
- **Agrupación:** agrupa actualizaciones en PRs revisables (`GitHub Actions & CI`, `Gradle plugins`, `NeoForge 1.21.1`, `MC 1.21.1 mod dependencies` y `Python tooling`).
- **Límites de compatibilidad MC 1.21.1 / JDK 21:** acota `neo_version` a `21.1.x`, `java-jdk` a `21`, `gradle` a `8.x`, `iris` a `+1.21.1-neoforge`, `emi` a `+1.21.1`, `jade` a `15.x`, `observable` a `5.x`, `python` a `3.12.x`, y mantiene excluidos `spark` y `kotlin-for-forge` (versionado por hash de Modrinth). También rastrea la versión fijada del validador `renovate` en `Taskfile.yml` y `.github/workflows/verify.yml`.

Ejecuta `task verify:renovate` para validar la configuración de forma estricta antes de hacer commit. La app hospedada Mend Renovate ya está instalada y activa en `Jorge-desing/mycelial-mind` (Issue `#3` Dependency Dashboard).

CI valida la configuración de Renovate y ejecuta `publishMods` con `publishDryRun=true` como parte de la verificación Gradle, comprobando que el release plugin prepara la vista previa sin publicar. El workflow `.github/workflows/release.yml` exige que el tag coincida con `v<mod_version>` de `gradle.properties`, valida `validate_agent_skills.py` y `codemode_sync.py --check --strict` antes de compilar, y adjunta el paquete standalone generado con `scripts/Package-Dist.ps1` (`.zip` + `.sha256`) junto al JAR y su checksum. Las releases locales también usan simulación por defecto. Consulta [Preparar una release](releasing.md) para generar una release sin subirla y para ver los requisitos de una publicación aprobada.

## Actualizar las dependencias de los estudios

Edita las versiones de NumPy, Pillow o scikit-image en `pyproject.toml`, ejecuta `uv lock` y vuelve a correr `task verify:assets`. Versiona el manifiesto y `uv.lock` juntos. scikit-image selecciona las operaciones de imagen usadas para generar las partículas versionadas. El servidor MCP usa su propio entorno.
