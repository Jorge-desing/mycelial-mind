# Guía XPBD, Cosserat Rods y Referencias Open-Source

Referencias gratuitas y de código abierto verificadas para evolucionar el motor de física clean-room de `HyphalVerletRope` y `HyphalPhysics` en Java 21 sin introducir dependencias nativas pesadas en el mod.

## 1. Fuentes Open-Source Recomendadas

| Recurso | Lenguaje / Licencia | Aporte clave para `Mycelial Mind` |
| --- | --- | --- |
| *Extended Position Based Dynamics* (Müller, Macklin, Chentanez, Jeschke; Ten Minute Physics) | Paper / teoría | Introduce *compliance* $\alpha = \frac{1}{k \Delta t^2}$ para independencia del paso de tiempo y rigidez físicamente consistente. |
| `InteractiveComputerGraphics/PositionBasedDynamics` | C++ (MIT) | Implementación de referencia de PBD/XPBD y varillas Cosserat (`stretch-shear` y `bend-twist`). |
| `GazzolaLab/PyElastica` (`pyelastica==1.0.0`, instalado en Python 3.12 local) | Python (BSD) | Varillas continuas Cosserat para sistemas biológicos (flagelos, zarcillos, raíces, hifas) usada como línea base offline en `scripts/hyphal_physics_lab.py`. |
| `Azmisov/corde_simulation` | C++ header-only | Formulación compacta de *Cosserat Rod Elements (CoRdE)* para cuerdas 3D y barras elásticas. |
| `gamedev-skills/awesome-gamedev-agent-skills` (`physics-tuning`) | Markdown (`SKILL.md`) | Heurísticas de timestep fijo, sub-stepping, amortiguación y CCD anti-tunneling. |

## 2. Ecuaciones de Referencia (Clean-Room Java)

### Integración Verlet actual (`HyphalVerletRope`)
$$\mathbf{x}_{i}^{n+1} = \mathbf{x}_{i}^{n} + d(\mathbf{x}_{i}^{n} - \mathbf{x}_{i}^{n-1}) + \mathbf{a}_{i} \Delta t^2$$

Donde $d$ es la amortiguación (`DEFAULT_DAMPING = 0.94`).

### Corrección de distancia XPBD (independiente de $\Delta t$)
Para una restricción de distancia $C(\mathbf{x}_i, \mathbf{x}_j) = \|\mathbf{x}_j - \mathbf{x}_i\| - L_0$ con masas inversas $w_i, w_j$ y *compliance* $\tilde{\alpha} = \alpha / \Delta t^2$:

$$\Delta \lambda = \frac{-C(\mathbf{x}) - \tilde{\alpha} \lambda}{w_i + w_j + \tilde{\alpha}}, \qquad \Delta \mathbf{x}_i = -w_i \Delta \lambda \hat{\mathbf{n}}, \qquad \Delta \mathbf{x}_j = +w_j \Delta \lambda \hat{\mathbf{n}}$$

### Mapeo conceptual hacia `HyphalMorphology`

| Morfología | `xpbdCompliance` | `xpbdBendingCompliance` | Interpretación XPBD / Cosserat |
| --- | --- | --- | --- |
| `EXPLORATORY` | `0.0040` | `0.065` | Alta *compliance* de estiramiento y flexión (látigo fino sensible al viento y contacto). |
| `ARTERIAL` | `0.0018` | `0.020` | Rigidez intermedia con onda peristáltica local en radio. |
| `TENDON` | `0.0003` | `0.008` | Baja *compliance* axial y de flexión (casi inextensible, almacena energía para latigazo). |
| `SPORANGIAL` | `0.0025` | `0.035` | Compliance medio-suave con masa localizada creciente según `sporangialCharge`. |

Ambas compliances se modulan dinámicamente en `HyphalVerletRope` (`computeXpbdCompliance` y `computeXpbdBendingCompliance`) por turgencia (`1.35 - 0.65 * turgor`) y cauterización (`* 0.55`). El paso unilateral de flexión de 3 puntos (`solveXpbdBendingPass`) aplica una reacción suave de centrado sobre el nodo `i + 1` (`midPull <= 0.25`) usando `xpbdBendLambdas` en `SolverWorkspace` (zero-GC) y se activa vía la sobrecarga de 25 argumentos de `stepVerletAdvanced` (los callers de 23/24 argumentos conservan el doblado ad-hoc por retrocompatibilidad).

### Curvatura biológica activa y contracción elástica (`Cosserat`)
- **Puntas libres `EXPLORATORY`:** `applyDistalTropicCurl` aplica un impulso suave (`EXPLORATORY_TROPIC_CURL_STRENGTH = 0.018D`) al tercio distal (`i >= 2n/3`) según `cachedTropicDir` (actualizado cada `10t` escalonados en `HyphalVeinEntity.refreshDistalTropicDirection`: huye de luz `>= 9` o se curva hacia soporte sólido cercano a `1..2` bloques). Solo opera con `!pinEnd`.
- **`TENDON` armado (`isTendonPrimed()`):** `computePrimedRestLengthFactor` contrae la longitud de reposo efectiva a `PRIMED_TENDON_REST_LENGTH_FACTOR = 0.92D` (tensión extra acotada que reduce la flecha a la mitad sin auto-ruptura).
- **Acoplamiento bend-twist (`TwistState`):** `stepCosseratTwist` integra un oscilador torsional amortiguado (`stiffness = 0.14`, `damping = 0.82`, tope `2.4 rad`) cargado por exceso de deformación y `TENDON` armado; sincronizado en `DATA_TWIST_ANGLE` solo con delta `>= 0.04F`, aplicado al giro helicoidal en `HyphalVeinRenderer` (respetando `isReducedUiMotion()`), mantenido despierto mientras `|twist| >= 0.04F` y liberado/reseteado con bono de retroceso (`<= 35%`) en `severAt`.

## 3. Checklist al Portar Fórmulas a Java 21

1. Verificar con `python .agents/skills/mycelial-hyphal-physics/scripts/hyphal_physics_lab.py` que la flecha y energía sean estables para `n = 2..32`.
2. Respetar `DEFAULT_MAX_SEGMENT_STRETCH` y `MAX_NODE_SPEED` para evitar picos al cargar chunks o al cortar una hebra.
3. No almacenar estado mutable estático compartido entre hilos de servidor y render; usar `SolverWorkspace` y `RenderScratch`.
4. Mantener compatibilidad con los `@GameTest` de `HomeostasisAndHyphalGameTests.java`.
