# Antislop (`during`) en Mycelial Mind

Este proyecto fija `antislop` en modo **`during`** mediante [.antislop/settings.json](../../.antislop/settings.json) (`{"mode": "during"}`), alineado con `%APPDATA%\antislop\settings.json`.

## 1. Activación condicional (solo superficies aplicables)
Aplica las skills locales `.agents/skills/antislop*` **únicamente** cuando la tarea genere, edite o revise:
- **UI y pantallas:** `src/main/java/**/client/screen/**`, `src/main/java/**/client/hud/**`, estudios web/HTML/CSS/JS o `DESIGN.md`.
- **Copy visible para usuarios:** `src/main/resources/assets/mycelialmind/lang/*.json`, `docs/**/*.md`, `README.md`.
- **Comentarios de código:** higiene y limpieza de comentarios redundantes (sin alterar lógica).

No actives ni cargues `antislop` para trabajo puro de backend, datos, infraestructura o pruebas sin esas superficies.

## 2. Anuncio y dirección visual
- Al activarse en una tarea aplicable, anuncia una sola vez: `antislop active: during (project preference).`
- Lee primero [DESIGN.md](../../DESIGN.md) (`Dial: ENERGY 2 / RHYTHM 2 / MOTION 1`), que define la identidad visual **Laboratorio Bio-Sináptico Abisal** y prevalece sobre valores genéricos.
- Carga siempre el núcleo `.agents/skills/antislop/SKILL.md` junto con la sub-skill específica de la superficie (`antislop-ui`, `antislop-copywriting`, `antislop-code`, `antislop-human`, `antislop-layoutmobile`, `antislop-pixel`).
- Las copias locales en `.agents/skills/antislop*` prevalecen sobre las globales en `C:\Users\Alex\.gemini\config\skills\antislop*`.

## 3. Convivencia con `deslop`, Delivery Gate y `neoforge-anti-slop`
- **`antislop` (`during`):** calidad visual, accesibilidad, copy humano y comentarios limpios mientras se diseña y edita.
- **Antislop Delivery Gate obligatorio en cada sesion:** `scripts/antislop_delivery_gate.py` (`task antislop:gate` / `task antislop:gate:staged`) se exige en **todas** las sesiones, incluso backend puro, datos o tests sin UI ni copy (reporte `Full` para UI nueva/rediseño, `Scoped` con bloques N/A para el resto). Bloquea Hard Gates medibles (`R-02` rayas, `R-16` buzzwords, emojis en headings/bullets MD, hallazgos de `deslop_check` y falta de sello PASS) en hooks de Antigravity, `.githooks/pre-commit` y CI (`verify.yml`). Las heuristicas de UI (`MycelialUiPalette`, `isReducedUiMotion`) y bloques de 4+ comentarios quedan como advertencia no bloqueante.
- **`deslop`:** puerta pre-commit sobre el diff propio (`run_deslop_check`, incluyendo `R-02` em-dash en `lang/` y `docs/`).
- **`neoforge-anti-slop`:** gobernanza Java 21 / NeoForge 1.21.1 / MixinExtras / DataGen / GameTest.
