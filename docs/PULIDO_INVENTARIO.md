# Inventario inicial del pulido integral

Corte de referencia: `515e16ef` y cambios locales sin confirmar presentes el 5 de diciembre de 2026. Este inventario inicia la etapa 1. Las filas describen áreas de revisión, no una certificación de calidad o cobertura completa.

El primer commit disponible es `d71c4586` (`2026-11-22`, “initial commit for Mycelial Mind v2.0.0”). El remoto `origin` no publica tags y la [página de Releases de GitHub](https://github.com/Jorge-desing/mycelial-mind/releases) indica que no hay releases. Se revisaron las referencias remotas, el reflog y los commits inalcanzables del clon: no apareció una línea de código anterior a v2.0.0. Las versiones antiguas que siguen abajo provienen del resumen de arquitectura de `AGENTS.md`, no de commits o paquetes históricos independientes; por eso son una guía de cobertura, no una cronología de publicación probada. No se atribuyen mecánicas concretas a v1.2–v1.9 porque no se encontró evidencia de esos cortes. Las veinte entregas principales disponibles desde v2.0 se detallan en [la matriz de campaña](CAMPAIGN_INTEGRATION_AUDIT.md).

## Cobertura reconstruida desde el origen documentado

| Corte conservado en `AGENTS.md` | Evolución que describe el inventario del proyecto | Estado de la evidencia histórica |
| --- | --- | --- |
| v0.6–v0.7 | Rangos BASE/MUTATED/ELITE, promoción gradual, habilidades activas, texturas por rango y señales audiovisuales de evolución. | Resumen de arquitectura; sin commits ni paquete histórico disponible para contrastar fechas o comportamiento original. |
| v0.8 | Expansión autónoma de la Colmena, maduración de nodos, asimilación de bloques e infección/conversión de criaturas. | Resumen de arquitectura; la implementación actual puede auditarse, pero la secuencia de cambios inicial no está en Git. |
| v0.9 | Marea Fúngica, Spore Behemoth y colmena de superficie al cruzar amenaza elevada. | Resumen de arquitectura; no hay artefacto etiquetado de esa versión en el remoto consultado. |
| v1.0 y pulido v1.5 | Dron y torretas de purificación, reparación/desatasco, inspección del Bio-Escáner y mantenimiento/QoL de sistemas existentes. | El documento registra ambas versiones como un mismo bloque de evolución; no prueba qué cambió específicamente en v1.5. |
| v1.1 | Armadura de Quitina evolutiva y arsenal con ataques secundarios, encantamientos y reparación. | Resumen de arquitectura; sin historial fuente anterior a v2.0. |
| v1.2–v1.9 | Sin cortes de versión enumerados en las fuentes históricas disponibles. | Brecha abierta. No inferir versiones, fechas ni cambios. Buscar respaldos/exportaciones del proyecto si aparecen. |
| v2.0.0 | Base inicial de Git y consolidación transversal: HiveBrain nativo, persistencia/sincronización, progresión dimensional y paquete de distribución. | Commit de origen verificable `d71c4586`; no representa el origen creativo del mod, sino el comienzo del historial versionado disponible. |
| v2.1.0–v2.5.0 y entregas posteriores | Actualizaciones recientes y veinte entregas de campaña registradas por commits/matriz; su integración funcional requiere la auditoría por sistema descrita abajo. | Historial versionado disponible desde v2.0; la matriz refleja contratos y pruebas, no equivale por sí sola a una campaña completa jugada. |

La revisión exhaustiva del origen queda parcialmente limitada por la ausencia de fuentes anteriores a v2.0: antes de afirmar compatibilidad de guardados antiguos, equilibrio original o regresiones entre v1.x, se necesitan al menos un paquete fuente, una exportación de Git, notas de versión o un mundo creado con esa implementación. El pulido continúa sobre todas las mecánicas históricamente descritas y todas las entregas que sí están en el historial disponible; la falta de archivos antiguos no se interpreta como que esas versiones no existieron.

| Área y antecedentes del historial | Implementación actual identificada | Etapa y comprobación pendiente |
| --- | --- | --- |
| Adaptación, estímulos y amenaza existentes en la base 2.0 | `hive/HiveMindSavedData.java`, `hive/DamageTelemetryTracker.java` | 2. Seguir umbrales, sinergias y persistencia en supervivencia. |
| Brotes, propagación y conexión con cuevas, `5760058c`, `1a64bd87`, `24864abc` | `world/MycelialOutbreakFeature.java`, `block/CreepingMyceliumBlock.java` | 4 y 6. Medir frecuencia natural y crecimiento por semilla. |
| IA táctica, `a0629ed1`, motor nativo `d0a66c78`, versiones 2–4.5 y HTN 2.0 | `entity/ai/brain/`, `hive/HiveBlackboard.java` | 3. Validar decisiones en encuentros naturales y coste en grupos. El lote de pruebas de cerebro pasó tras aislar arenas concurrentes. |
| Colonia soberana `1fea59ab`, memorias y dialectos `5e2f0318` | `colony/SovereignColonyData.java`, `colony/SovereignColonyDirector.java` | 5. Examinar enseñanza, llamadas y persistencia jugando. |
| Engramas y ciclos `bc55d5b8`, expediciones `3858953e` | `hive/HiveCycleDirector.java`, `hive/PostMatriarchExpeditionDirector.java` | 9. Recorrer progresión y decisiones sin preparar hitos. |
| Jefes y estados de combate `3a49902b`, `40a6f743` | `entity/` y paneles de jefe en `client/hud/` | 7 y 11. Observar fases y defensas durante combate, incluso resoluciones pequeñas. |
| Códice y experiencia de usuario `81b358d9`, `047ab04a`, `20760cd8` | `client/screen/`, `client/hud/BioScannerHudOverlay.java` | 11. Contrastar textos y estados reales en EN/ES. |
| Ecosistema y equilibrio `a0d041c9`, `a01a851d` | `hive/EcosystemSynergyEngine.java`, bloques e ítems | 4 y 8. Medir costes y efectos durante la progresión. |
| Generación y estructuras `a3b50cea`, `c103fdcd`, `fb8c8cde` | `world/` y recursos generados | 6. Revisar accesibilidad y distribución en varias semillas. |
| Audio y efectos `93dfe6cf` a `8387ebf8` | `client/ClientSoundscapeDirector.java`, `scripts/sound_studio/` | 10. Evaluar avisos y escucha efectiva, además de métricas. |
| Modelos y texturas, incluidas flores y armas | `client/model/`, `scripts/model_studio/`, `scripts/texture_studio/` | 10. Inspeccionar movimiento, fases y rangos en cliente. |
| Compatibilidad e integración NeoForge, oleadas 1–4 | `compat/`, `registry/`, proveedores de datos | 8 y 12. Comprobar dependencias opcionales, recetas y servidor dedicado. |
| Entregas v2.1–v2.5 y campaña posterior | Matriz de campaña y clases `hive/`, `colony/`, `world/` | 2–9. Verificar las veinte filas en sus interacciones y actualizar la evidencia. |

## Estado de verificación

En la revisión de persistencia se abrió y guardó limpiamente una copia de un mundo de diagnóstico identificado como v2.3.0; los datos NBT de Colmena consultados se conservaron. Una colonia preparada también se cargó, modificó y reabrió: se corrigió el guardado de moral recalculada y de cambios de enlaces, y se preservan registros de trabajadores no indexados. Las pruebas dirigidas cubren retirada definitiva, motivo de descarga invocado y daño letal preparado. Siguen sin cubrir descarga y recarga físicas, huérfanos históricos, jugador conectado en el mundo antiguo y recorrido natural de colonia.

El 5 de diciembre, `test` y `archTest` pasaron en el árbol local completo; `hive_brain_clean_room` pasó tres veces tras separar la arena de herencia; y `runHiveLifecycleSmoke` comprobó aislamiento de infusiones y dialectos en dos mundos preparados. También se ejecutó una rampa de estímulos en un servidor aislado (43.2 % de amenaza, tres rasgos activados) y `mycelial verify all` pasó los 24 escenarios después de corregir el contrato obsoleto de 36 a 43 entradas de compatibilidad del banco. La verificación ahora identifica qué grupo de contratos falla. El puente superó 53 pruebas y las ocho skills pasan validación.

Estas comprobaciones usan comandos RCON y estados preparados en un mundo aislado; no acreditan una campaña de supervivencia desde cero jugada con controles, rendimiento prolongado en una partida, escucha subjetiva, ni migración de un mundo real. Quedan pendientes la línea base de servidor con carga natural y perfiles spark/JFR, inventariar versiones previas a la base Git, completar la auditoría por sistema, recorrer supervivencia individual desde cero, revisar compatibilidad en juego y validar migraciones selectivas con copias de mundos representativos. El árbol conserva numerosos cambios previos sin confirmar que deben atribuirse antes de integrar.
