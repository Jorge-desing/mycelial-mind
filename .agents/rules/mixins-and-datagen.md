---
trigger: always_on
description: Reglas estrictas de integridad para Mixins, separación cliente/servidor y DataGen en NeoForge 1.21.1
---

## Reglas Estrictas: Mixins y DataGen (NeoForge 1.21.1)
- **Integridad de IDs:** Nunca cambies los nombres de registro (`ResourceLocation`) de bloques, ítems, entidades o DataComponents durante una refactorización, ya que corrompe los mundos existentes.
- **Separación Cliente/Servidor:** Al limpiar imports o clases, nunca introduzcas referencias a paquetes `net.minecraft.client.*` dentro de clases comunes (`common`), para evitar crashes en servidores dedicados (`Dist.DEDICATED_SERVER`).
- **DataGen primero:** Si un JSON en `src/generated/resources` está obsoleto, no lo edites a mano; limpia la clase `DataProvider` correspondiente y solicita ejecutar `./gradlew runData`.
- **Mixins inmutables en firma:** Jamás alteres los parámetros, el orden de argumentos, `CallbackInfo` / `CallbackInfoReturnable` ni el tipo de retorno de métodos anotados con `@Inject` o similares.
- **Aislamiento de helpers en Mixins:** Todo método o campo auxiliar agregado dentro de una clase `@Mixin` debe llevar `@Unique` y no debe ser llamado desde fuera del propio Mixin (usa interfaces `Duck` o `@Accessor` si necesitas acceso externo).
- **Cero edición manual en `src/generated`:** Nunca edites ni borres archivos manualmente dentro de `src/generated/resources`. Toda limpieza de modelos, recetas, tags o traducciones generadas se hace modificando las clases de `DataProvider` y ejecutando `./gradlew runData`.
- **Validación completa:** Tras cualquier limpieza o refactorización, ejecuta `./gradlew classes` (o `compileJava`) antes de dar la tarea por terminada. Después de tocar Mixins o DataGen, verifica siempre con `./gradlew compileJava runData`.
