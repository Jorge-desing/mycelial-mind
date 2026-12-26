# Guardrails de `deslop` para Mycelial Mind

`deslop` limpia ruido real en código propio sin romper invariantes de Minecraft `1.21.1`, NeoForge `21.1.267`, ArchUnit ni el puente MCP. Ante cualquier duda en una frontera crítica, conserva el símbolo y documéntalo si hace falta.

## 1. Fronteras Intocables (NO eliminar ni "simplificar")

| Área | Por qué debe conservarse |
| --- | --- |
| **Mixins (`**/mixin/**`, `*.mixins.json`)** | Nunca alteres firmas `@Inject`/`@WrapOperation`/`@ModifyExpressionValue`/`@WrapWithCondition` ni quites `@Unique` en helpers internos (`MixinInfrastructureTest`). |
| **Registros e IDs (`registry/Mod*.java`, `DataComponents`)** | Nunca renombres `ResourceLocation` ni simplifiques registros en línea si alteran el orden o el tipo registrado (`DataGenIntegrityTest`). |
| **Serialización (`StreamCodec`, `Codec`, `CompoundTag`)** | Mantén validaciones defensivas de red/NBT y orden exacto de campos; no elimines guards ante payloads corruptos de clientes. |
| **Aislamiento Cliente/Servidor y Compat (`client/`, `compat.<modid>`)** | No colapses wrappers que separan `Dist.CLIENT` del código común ni fusiones entre subpaquetes `compat.*` (`MycelialArchitectureTest` ArchUnit). |
| **Fachadas API y hooks de prueba** | Conserva fachadas públicas o de test (`MycelialParticles`, `HiveBrainKey`, `Client*Cache`, `HyphalPhysics`, `MycelialConfig.read*Safe`, `@GameTest` templates, re-exports en `scripts/mcp/server.py`). |
| **Código generado o externo** | Excluido: `src/generated/**`, `FastNoiseLite.java`, `*Model.java` generados por `model_studio`. |
| **Decoradores MCP y CLI (`scripts/mcp/tools/*.py`)** | No marques como envoltorio vacío una función decorada con `@_s._tool(...)` o un endpoint async que delega en `asyncio.to_thread(...)` / `_run_subprocess_async`. |

## 2. Qué Sí Eliminar (Ejemplos Concretos)

### Java 21
- **Envoltorio privado vacío:**
  - *Eliminar:* `private int computeCost(int n) { return calculateRawCost(n); }` usado solo una vez -> llamar directamente a `calculateRawCost(n)`.
- **Abstracción prematura:**
  - *Eliminar:* una interfaz o clase `internal` creada en el mismo diff con una única implementación y un solo llamador de 3 líneas.
- **Comentarios y banners:**
  - *Eliminar:* `// ==================== HELPERS ====================`, `// Step 1: iterate entries`, `// Main logic`, `} // end for`, `@SuppressWarnings("unchecked")` sin comentario de por qué es seguro.
- **Catch silencioso en lógica interna:**
  - *Eliminar:* `try { ... } catch (Exception ignored) {}` en rutas internas deterministas; propagar o manejar el tipo de excepción concreto.

### Python (`scripts/**/*.py`)
- **Envoltorio sin valor:**
  - *Eliminar:* `def _wrap(x, y): return _real(x, y)` sin decoradores ni adaptación de contrato.
- **Supresiones genéricas:**
  - *Eliminar:* `# type: ignore` sin código (`# type: ignore[arg-type]`) o `except Exception: pass` en utilidades internas.

### PowerShell (`scripts/**/*.ps1`)
- **Comentarios obvios o separadores:**
  - *Eliminar:* `# -------------------- Run tests --------------------` o `# Step 1: set variable` encima de `$x = ...`.
- **Bloques `try { ... } catch {}` vacíos** en scripts de automatización (si se ignora un error esperado, documentar el motivo concreto o comprobar `$LASTEXITCODE` explícitamente).
