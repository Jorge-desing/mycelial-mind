---
trigger: glob
globs: "{config/pmd/**,rewrite.yml}"
---

# Enrutamiento Automático: `clean-slop`

Antes de ejecutar `/clean-slop`, recetas OpenRewrite o barridos globales de Spotless/PMD/CPD, **lee obligatoriamente** `.agents/skills/clean-slop/SKILL.md` y usa `run_clean_slop_check` vía CodeMode.
