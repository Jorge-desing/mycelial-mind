---
trigger: glob
globs: "{DESIGN.md,.antislop/**,src/main/java/**/client/screen/**,src/main/java/**/client/hud/**,src/main/resources/assets/mycelialmind/lang/*.json,docs/**/*.md,README.md}"
---

# Enrutamiento Automático: `antislop` (`during`)

Al generar, editar o revisar UI, pantallas, HUD, copy visible o comentarios de código, lee [DESIGN.md](../../DESIGN.md) y `.agents/rules/antislop-during.md`, anuncia `antislop active: during (project preference).` una sola vez y carga las skills aplicables:
- Núcleo: `.agents/skills/antislop/SKILL.md`
- UI y estilo: `.agents/skills/antislop-ui/SKILL.md`
- Copy y texto: `.agents/skills/antislop-copywriting/SKILL.md`
- Comentarios de código: `.agents/skills/antislop-code/SKILL.md`
- Accesibilidad y contraste: `.agents/skills/antislop-human/SKILL.md`
- Layout adaptable: `.agents/skills/antislop-layoutmobile/SKILL.md`
- Reproducción pixel 1:1: `.agents/skills/antislop-pixel/SKILL.md`
