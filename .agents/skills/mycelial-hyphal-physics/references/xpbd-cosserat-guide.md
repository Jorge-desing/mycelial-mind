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

| Morfología | Parámetro clave actual | Interpretación XPBD / Cosserat |
| --- | --- | --- |
| `EXPLORATORY` | `maxTensionRatio = 1.45`, `growthIntervalFactor = 0.75` | Alta *compliance* de flexión (látigo fino sensible al viento y contacto). |
| `ARTERIAL` | `maxTensionRatio = 1.75`, `bareDragBase = 0.74` | Núcleo más pesado con onda peristáltica local en radio. |
| `TENDON` | `maxTensionRatio = 2.05`, `bareDragBase = 0.56` | Baja *compliance* de estiramiento (casi inextensible, almacena energía para latigazo). |
| `SPORANGIAL` | `maxTensionRatio = 1.55`, `SPORANGIAL_MATURATION_STEP = 0.005` | Masa localizada creciente en nodos centrales según `sporangialCharge`. |

## 3. Checklist al Portar Fórmulas a Java 21

1. Verificar con `python .agents/skills/mycelial-hyphal-physics/scripts/hyphal_physics_lab.py` que la flecha y energía sean estables para `n = 2..32`.
2. Respetar `DEFAULT_MAX_SEGMENT_STRETCH` y `MAX_NODE_SPEED` para evitar picos al cargar chunks o al cortar una hebra.
3. No almacenar estado mutable estático compartido entre hilos de servidor y render; usar `SolverWorkspace` y `RenderScratch`.
4. Mantener compatibilidad con los `@GameTest` de `HomeostasisAndHyphalGameTests.java`.
