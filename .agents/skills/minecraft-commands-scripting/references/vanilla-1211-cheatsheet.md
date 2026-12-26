# Cheat Sheet de Comandos Minecraft 1.21.1 (Mycelial Mind)

Referencia rápida exacta para `1.21.1` (sin comandos de `26.x` ni sintaxis legacy NBT de `1.20.4`).

## 1. `/execute` (Encadenamiento y Contexto)

- `execute as <targets> at @s run <cmd>`: cambia ejecutor y posición/rotación a cada entidad.
- `execute in mycelialmind:deep_mycelium positioned <x> <y> <z> run <cmd>`: ejecuta dentro de la dimensión del mod.
- `execute if|unless entity <selector> run <cmd>`: condicional por presencia de entidad.
- `execute if|unless block <pos> <block> run <cmd>`: condicional por estado de bloque.
- `execute store result score <target> <obj> run <cmd>`: guarda el valor entero retornado por un comando (útil con `/mycelial ...` o `data get`).

## 2. Selectores de Entidades

- `@p` jugador más cercano, `@a` todos los jugadores, `@e` todas las entidades, `@s` ejecutor actual.
- Filtros útiles en pruebas del mod:
  - `@e[type=mycelialmind:chitin_brute,distance=..32,sort=nearest,limit=1]`
  - `@e[type=#mycelialmind:mycelial_mobs,distance=..48]`
  - `@a[gamemode=survival,distance=..24]`

## 3. DataComponents en `1.21.1` (reemplaza `{NBT}` de ítems)

En `1.21.1` los ítems usan corchetes `[component=valor]`:
```mcfunction
give @p mycelialmind:field_engram[mycelialmind:engram_id="mycelialmind:spore_adaptation"] 1
give @p mycelialmind:chitin_chestplate[minecraft:enchantments={levels:{"mycelialmind:bio_ward":2}}] 1
```

## 4. Diagnóstico Rápido por RCON

```mcfunction
mycelial status
mycelial ai cortex
mycelial homeostasis status
mycelial worldgen audit
mycelial colony status
```
