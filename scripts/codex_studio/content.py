"""Root assembler for the restructured Mycelial Mind (v2.2.0) Codex (8 Balanced Chapters + Field Engram Archive)."""

from __future__ import annotations

from dataclasses import replace
from typing import Dict, List, Sequence, Tuple

from .content_part1 import build_chapters_1_to_4
from .content_part2 import build_chapters_5_to_8
from .content_part3 import build_chapters_9_to_12
from .helpers import lt
from .schema import CodexBook, CodexChapter, CodexEntry, CodexPage


def _retitle_pages(pages: Sequence[CodexPage], base_es: str, base_en: str) -> Tuple[CodexPage, ...]:
    total = len(pages)
    out: List[CodexPage] = []
    for idx, p in enumerate(pages, 1):
        suffix = f" ({idx}/{total})" if total > 1 else ""
        out.append(replace(p, title=lt(f"{base_es}{suffix}", f"{base_en}{suffix}")))
    return tuple(out)


def _split_endgame_cycles(cycles_entry: CodexEntry) -> Dict[str, CodexEntry]:
    pages = cycles_entry.pages
    # Pages 1..4: Cycles & Mutators; Pages 5..9: Enclaves & Expeditions; Pages 10..11: Field Synergies
    e_cycles = replace(
        cycles_entry,
        pages=_retitle_pages(pages[:4], "Protocolo de Ciclos y Mutadores", "Hive Cycle Protocol & Mutators"),
    )
    e_expeditions = CodexEntry(
        id="enclaves_expediciones",
        order=2,
        title=lt("Enclaves, Colonia y Expediciones", "Enclaves, Colony & Expeditions"),
        subtitle=lt(
            "Biopsia SYNAPSE, corredores 256m, asedios y Anclas Resonantes",
            "SYNAPSE biopsy, 256m corridors, sieges & Resonant Anchors",
        ),
        icon_item="mycelialmind:sovereign_nexus",
        x=2,
        y=0,
        parents=("ciclos_de_la_colmena",),
        unlock_gate="post_matriarch",
        registry_refs=("PostMatriarchExpeditionDirector", "SovereignColonyDirector", "SovereignNexusScreen"),
        pages=_retitle_pages(
            pages[4:9],
            "Colonia Soberana y Expediciones",
            "Sovereign Colony & Expeditions",
        ),
    )
    e_synergies = CodexEntry(
        id="sinergias_ecosistemicas_endgame",
        order=3,
        title=lt("Sinergias Ecosistémicas de Campo", "Field Ecosystem Synergies"),
        subtitle=lt(
            "Savia, Diplomacia, Engaño Pavloviano, Quimeras y botín de jefes",
            "Root Sap, Diplomacy, Pavlovian Deception, Chimeras & boss loot",
        ),
        icon_item="mycelialmind:resonant_sap_elixir",
        x=4,
        y=0,
        parents=("enclaves_expediciones",),
        unlock_gate="post_matriarch",
        registry_refs=("EcosystemSynergyEngine",),
        pages=_retitle_pages(
            pages[9:],
            "Sinergias Ecosistémicas",
            "Ecosystem Synergies",
        ),
    )
    return {
        e_cycles.id: e_cycles,
        e_expeditions.id: e_expeditions,
        e_synergies.id: e_synergies,
    }


def _place(
    pool: Dict[str, CodexEntry],
    spec: Sequence[Tuple[str, int, int, Tuple[str, ...]]],
) -> Tuple[CodexEntry, ...]:
    placed: List[CodexEntry] = []
    seen_xy = set()
    for order, (entry_id, gx, gy, parents) in enumerate(spec, 1):
        base = pool.pop(entry_id)
        if (gx, gy) in seen_xy:
            raise ValueError(f"Duplicate node coordinates ({gx}, {gy}) on entry {entry_id}")
        seen_xy.add((gx, gy))
        placed.append(replace(base, order=order, x=gx, y=gy, parents=parents))
    return tuple(placed)


def build_codex_book() -> CodexBook:
    """Assemble the restructured 9-section (8 chapters + Engram Archive) Mycelial Mind Codex."""
    raw_chapters = (
        *build_chapters_1_to_4(),
        *build_chapters_5_to_8(),
        *build_chapters_9_to_12(),
    )
    pool: Dict[str, CodexEntry] = {}
    for ch in raw_chapters:
        for entry in ch.entries:
            if entry.id == "ciclos_de_la_colmena" and len(entry.pages) >= 11:
                pool.update(_split_endgame_cycles(entry))
            else:
                pool[entry.id] = entry

    ch1 = CodexChapter(
        id="primer_brote",
        number=1,
        title=lt("Primer Brote y Telemetría", "First Outbreak & Telemetry"),
        subtitle=lt(
            "Inicio de partida, Bio-Escáner, 4 efectos y 34 partículas",
            "Opening loop, Bio-Scanner, 4 clinical effects & 34 particles",
        ),
        icon_item="mycelialmind:bio_scanner",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("identidad_organismica", 0, 0, ()),
                ("supervivencia_dia_uno", 2, 0, ("identidad_organismica",)),
                ("bio_scanner_telemetria", 4, 0, ("supervivencia_dia_uno",)),
                ("efectos_clinicos", 1, 2, ("supervivencia_dia_uno",)),
                ("atlas_particulas", 3, 2, ("bio_scanner_telemetria",)),
            ],
        ),
    )

    ch2 = CodexChapter(
        id="mente_colmena",
        number=2,
        title=lt("Mente Colmena e IA Táctica", "Hive Mind & Tactical AI"),
        subtitle=lt(
            "4 Actos, Memoria Inmune, Sinergias, Hábitos, Engaño y HiveBrain",
            "4 Acts, Immune Memory, Synergies, Habits, Deception & HiveBrain",
        ),
        icon_item="mycelialmind:hive_heart",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("actos_y_amenaza", 0, 0, ()),
                ("motor_metas_progresion", 2, 0, ("actos_y_amenaza",)),
                ("oleadas_marea_remision", 4, 0, ("motor_metas_progresion",)),
                ("enrutamiento_memoria", 0, 2, ("actos_y_amenaza",)),
                ("estimulos_y_rasgos", 2, 2, ("enrutamiento_memoria",)),
                ("sinergias_evolutivas", 4, 2, ("estimulos_y_rasgos",)),
                ("habitos_telemetria", 6, 2, ("estimulos_y_rasgos",)),
                ("engano_pavloviano", 6, 4, ("habitos_telemetria",)),
                ("arquitectura_hivebrain", 0, 4, ("enrutamiento_memoria",)),
                ("doctrina_escuadron_pacing", 2, 4, ("arquitectura_hivebrain",)),
                ("campo_batalla_vivo", 4, 4, ("doctrina_escuadron_pacing",)),
            ],
        ),
    )

    ch3 = CodexChapter(
        id="bestiario",
        number=3,
        title=lt("Bestiario y Aliados", "Bestiary & Allies"),
        subtitle=lt(
            "20 especies HiveBrain, jefes, quimeras, fauna de sima y 20 huevos",
            "20 HiveBrain species, bosses, chimeras, sinkhole fauna & 20 eggs",
        ),
        icon_item="mycelialmind:sporeling_spawn_egg",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("rangos_y_primordiales", 0, 0, ()),
                ("bestiario_enjambre_ligero", 2, 0, ("rangos_y_primordiales",)),
                ("bestiario_artilleria_fuego", 4, 0, ("bestiario_enjambre_ligero",)),
                ("bestiario_ingenieros_soporte", 6, 0, ("bestiario_artilleria_fuego",)),
                ("bestiario_pesados_mimico", 2, 2, ("bestiario_enjambre_ligero",)),
                ("bestiario_elite_campeon", 4, 2, ("bestiario_pesados_mimico",)),
                ("bestiario_jefe_hive_core", 6, 2, ("bestiario_elite_campeon",)),
                ("bestiario_jefe_matriarca", 8, 2, ("bestiario_jefe_hive_core",)),
                ("bestiario_aliados_quimera", 2, 4, ("rangos_y_primordiales",)),
                ("fauna_sima_micelial", 4, 4, ("bestiario_aliados_quimera",)),
                ("proyectiles_y_huevos", 6, 4, ("bestiario_pesados_mimico",)),
            ],
        ),
    )

    ch4 = CodexChapter(
        id="red_biotecnologia",
        number=4,
        title=lt("Red Sináptica y Biotecnología", "Synaptic Net & Biotech"),
        subtitle=lt(
            "Nodos, Injerto, Viaje Micorrizal 96m, Mesa N1–N3, Mutágenos y Diplomacia",
            "Nodes, Graft, 96m Fast Travel, Bench T1–T3, Mutagens & Diplomacy",
        ),
        icon_item="mycelialmind:synaptic_research_bench",
        unlock_gate="act_2",
        entries=_place(
            pool,
            [
                ("nodos_y_malla_sinaptica", 0, 0, ()),
                ("injerto_y_viaje_micorrizal", 2, 0, ("nodos_y_malla_sinaptica",)),
                ("acustica_micorrizal_senuelo", 4, 0, ("injerto_y_viaje_micorrizal",)),
                ("mesa_investigacion_sinaptica", 0, 2, ("nodos_y_malla_sinaptica",)),
                ("simbiosis_mutagenos", 2, 2, ("mesa_investigacion_sinaptica",)),
                ("cisma_y_diplomacia_quimica", 4, 2, ("simbiosis_mutagenos",)),
            ],
        ),
    )

    ch5 = CodexChapter(
        id="arsenal_defensa",
        number=5,
        title=lt("Arsenal, Quitina y Bastión", "Arsenal, Chitin & Bastion"),
        subtitle=lt(
            "Quitina evolutiva, armas, 4 Reliquias, Pilones y Torretas",
            "Evolving Chitin, weapons, 4 Relics, Pylons & Turrets",
        ),
        icon_item="mycelialmind:chitin_chestplate",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("armadura_quitina_reactiva", 0, 0, ()),
                ("arsenal_tactico_completo", 2, 0, ("armadura_quitina_reactiva",)),
                ("reliquias_endgame", 4, 0, ("arsenal_tactico_completo",)),
                ("bastion_defensivo", 2, 2, ("armadura_quitina_reactiva",)),
            ],
        ),
    )

    ch6 = CodexChapter(
        id="mundo_dimension",
        number=6,
        title=lt("Mundo, Dimensiones y Homeostasis", "Worldgen, Dimensions & Homeostasis"),
        subtitle=lt(
            "Overworld, Micelio Profundo (3 biomas), Santuario, Ciudadela y Quistes",
            "Overworld, Deep Mycelium (3 biomes), Sanctum, Citadel & Cysts",
        ),
        icon_item="mycelialmind:mycelial_rift",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("generacion_overworld_ruido", 0, 0, ()),
                ("micelio_profundo_y_biomas", 2, 0, ("generacion_overworld_ruido",)),
                ("megaestructuras_santuario_ciudadela", 4, 0, ("micelio_profundo_y_biomas",)),
                ("homeostasis_dimensional", 2, 2, ("micelio_profundo_y_biomas",)),
            ],
        ),
    )

    ch7 = CodexChapter(
        id="endgame_colonia",
        number=7,
        title=lt("Endgame: Colonia y Ciclos", "Endgame: Colony & Cycles"),
        subtitle=lt(
            "Ciclos post-Matriarca, Colonia Soberana, Expediciones y Sinergias",
            "Post-Matriarch Cycles, Sovereign Colony, Expeditions & Synergies",
        ),
        icon_item="mycelialmind:sovereign_nexus",
        unlock_gate="post_matriarch",
        entries=_place(
            pool,
            [
                ("ciclos_de_la_colmena", 0, 0, ()),
                ("enclaves_expediciones", 2, 0, ("ciclos_de_la_colmena",)),
                ("sinergias_ecosistemicas_endgame", 4, 0, ("enclaves_expediciones",)),
            ],
        ),
    )

    ch8 = CodexChapter(
        id="economia_referencia",
        number=8,
        title=lt("Economía, Secretos y Técnica", "Economy, Secrets & Tech"),
        subtitle=lt(
            "Bloques/Ítems, Recetas, Botín, 8 Secretos, Logros, Configs y Red v31",
            "Blocks/Items, Recipes, Loot, 8 Secrets, Advancements, Configs & Net v31",
        ),
        icon_item="mycelialmind:mycelial_codex",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("catalogo_bloques_items", 0, 0, ()),
                ("recetas_36_datapack", 2, 0, ("catalogo_bloques_items",)),
                ("vanilla_brew_compost_trades", 4, 0, ("catalogo_bloques_items",)),
                ("botin_48_tablas", 6, 0, ("recetas_36_datapack",)),
                ("redstone_y_ecosistema_mods", 8, 0, ("vanilla_brew_compost_trades",)),
                ("secretos_pistas_seguras", 0, 2, ()),
                ("secretos_revelaciones_spoiler", 2, 2, ("secretos_pistas_seguras",)),
                ("logros_30_advancements", 4, 2, ("secretos_pistas_seguras",)),
                ("configuracion_cliente_servidor", 6, 2, ("redstone_y_ecosistema_mods",)),
                ("comandos_red_y_verificacion", 8, 2, ("configuracion_cliente_servidor",)),
            ],
        ),
    )

    ch9 = CodexChapter(
        id="archivo_engramas",
        number=9,
        title=lt("Archivo de Engramas de Campo", "Field Engram Archive"),
        subtitle=lt(
            "Los 10 recuerdos sinápticos descubiertos en campaña (Engramas I–X)",
            "All 10 synaptic field memories discovered in campaign (Engrams I–X)",
        ),
        icon_item="mycelialmind:volatile_engram",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("engram_outbreak_signal", 0, 0, ()),
                ("engram_synaptic_bloom", 2, 0, ("engram_outbreak_signal",)),
                ("engram_chitin_resonance", 4, 0, ("engram_synaptic_bloom",)),
                ("engram_hyphal_memory", 6, 0, ("engram_chitin_resonance",)),
                ("engram_tide_pressure", 8, 0, ("engram_hyphal_memory",)),
                ("engram_mimic_deception", 8, 2, ("engram_tide_pressure",)),
                ("engram_homeostasis_trauma", 6, 2, ("engram_mimic_deception",)),
                ("engram_primordial_lineage", 4, 2, ("engram_homeostasis_trauma",)),
                ("engram_matriarch_requiem", 2, 2, ("engram_primordial_lineage",)),
                ("engram_overmind_cycle", 0, 2, ("engram_matriarch_requiem",)),
            ],
        ),
    )

    if pool:
        raise AssertionError(f"Unplaced Codex entries remained after restructuring: {sorted(pool)}")

    return CodexBook(
        id="mycelial_codex",
        title=lt("Códice de la Colmena Viva", "Codex of the Living Hive"),
        subtitle=lt(
            "Enciclopedia estructural de Mycelial Mind v2.2.0 (8 Capítulos + Archivo de Engramas)",
            "Restructured Encyclopedia of Mycelial Mind v2.2.0 (8 Chapters + Engram Archive)",
        ),
        tooltip=lt(
            "Manual vivo con Red Sináptica, Bestiario, Biotecnología, Homeostasis, Colonia y Archivo de Engramas.",
            "Living manual featuring Synaptic Web, Bestiary, Biotech, Homeostasis, Colony & Engram Archive.",
        ),
        icon_item="mycelialmind:bio_scanner",
        chapters=(ch1, ch2, ch3, ch4, ch5, ch6, ch7, ch8, ch9),
    )
