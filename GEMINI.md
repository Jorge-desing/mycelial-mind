# Mycelial Mind — Reglas del Proyecto (Índice)

Las instrucciones canónicas están en [AGENTS.md](AGENTS.md) y `.agents/rules/*`:
- **Memoria (`MEMORY.md`):** primer paso leer `mycelial://memory/summary` + `mycelial://memory/tail`; último paso anexar (`Append=true`) sin editar entradas previas ([memory-protocol.md](.agents/rules/memory-protocol.md)).
- **CodeMode-first:** auditar y operar vía `mycelial-mind-dev` (`search`, `get_schema`, `execute`); consola directa solo como fallback ([codemode-first.md](.agents/rules/codemode-first.md)).
- **Cierre Git obligatorio:** revisar diff, `run_deslop_check`, commit, push a `origin`, vigilar CI, merge e integrar en local ([git-auto-commit.md](.agents/rules/git-auto-commit.md)).
- **Diseño inédito:** preservar el núcleo de *Mycelial Mind* y exigir unicidad en nuevas mecánicas ([mod-vision-and-originality.md](.agents/rules/mod-vision-and-originality.md)).
- **Higiene, Mixins y DataGen:** zona `.agent-tmp/`, sin `net.minecraft.client.*` en `common`, firmas `@Inject` inmutables, helpers `@Unique`, nunca editar `src/generated/` a mano ([mixins-and-datagen.md](.agents/rules/mixins-and-datagen.md), [docs/agent-handbook.md](docs/agent-handbook.md)).
- **Antislop (`during`):** solo en UI, copy visible o comentarios; lee [DESIGN.md](DESIGN.md) y [.agents/rules/antislop-during.md](.agents/rules/antislop-during.md) (`.antislop/settings.json`).
