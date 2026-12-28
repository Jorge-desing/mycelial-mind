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
    spec: Sequence[Tuple[str, int, int, Tuple[str, ...]] | Tuple[str, int, int, Tuple[str, ...], str]],
) -> Tuple[CodexEntry, ...]:
    placed: List[CodexEntry] = []
    seen_xy = set()
    for order, item in enumerate(spec, 1):
        entry_id, gx, gy, parents = item[0], item[1], item[2], item[3]
        base = pool.pop(entry_id)
        if (gx, gy) in seen_xy:
            raise ValueError(f"Duplicate node coordinates ({gx}, {gy}) on entry {entry_id}")
        seen_xy.add((gx, gy))
        gate = item[4] if len(item) > 4 else base.unlock_gate
        placed.append(replace(base, order=order, x=gx, y=gy, parents=parents, unlock_gate=gate))
    return tuple(placed)


def build_codex_book() -> CodexBook:
    """Assemble the restructured 10-section (9 player chapters + Technical Appendix) Mycelial Mind Codex."""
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
                ("identidad_organismica", 0, 0, (), "always"),
                ("supervivencia_dia_uno", 2, 0, ("identidad_organismica",), "always"),
                ("bio_scanner_telemetria", 4, 0, ("supervivencia_dia_uno",), "milestone:bio_scanner"),
                ("efectos_clinicos", 1, 2, ("supervivencia_dia_uno",), "research:spore_found"),
                ("atlas_particulas", 3, 2, ("bio_scanner_telemetria",), "milestone:bio_scanner"),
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
                ("actos_y_amenaza", 0, 0, (), "always"),
                ("motor_metas_progresion", 2, 0, ("actos_y_amenaza",), "milestone:bio_scanner"),
                ("oleadas_marea_remision", 4, 0, ("motor_metas_progresion",), "act_2"),
                ("enrutamiento_memoria", 0, 2, ("actos_y_amenaza",), "research:spore_found"),
                ("estimulos_y_rasgos", 2, 2, ("enrutamiento_memoria",), "trait_count:1"),
                ("sinergias_evolutivas", 4, 2, ("estimulos_y_rasgos",), "trait_count:2"),
                ("habitos_telemetria", 6, 2, ("estimulos_y_rasgos",), "act_2"),
                ("engano_pavloviano", 6, 4, ("habitos_telemetria",), "act_3"),
                ("arquitectura_hivebrain", 0, 4, ("enrutamiento_memoria",), "trait_count:1"),
                ("doctrina_escuadron_pacing", 2, 4, ("arquitectura_hivebrain",), "act_2"),
                ("campo_batalla_vivo", 4, 4, ("doctrina_escuadron_pacing",), "act_3"),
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
        unlock_gate="milestone:bio_scanner",
        entries=_place(
            pool,
            [
                ("rangos_y_primordiales", 0, 0, (), "species_count:1"),
                ("bestiario_enjambre_ligero", 2, 0, ("rangos_y_primordiales",), "species_count:1"),
                ("bestiario_artilleria_fuego", 4, 0, ("bestiario_enjambre_ligero",), "species_count:3"),
                ("bestiario_ingenieros_soporte", 6, 0, ("bestiario_artilleria_fuego",), "act_2"),
                ("bestiario_pesados_mimico", 2, 2, ("bestiario_enjambre_ligero",), "act_2"),
                ("bestiario_elite_campeon", 4, 2, ("bestiario_pesados_mimico",), "act_3"),
                ("bestiario_jefe_hive_core", 6, 2, ("bestiario_elite_campeon",), "act_3"),
                ("bestiario_jefe_matriarca", 8, 2, ("bestiario_jefe_hive_core",), "deep_mycelium"),
                ("bestiario_aliados_quimera", 2, 4, ("rangos_y_primordiales",), "milestone:synthesized_biotech"),
                ("fauna_sima_micelial", 4, 4, ("bestiario_aliados_quimera",), "act_2"),
                ("proyectiles_y_huevos", 6, 4, ("bestiario_pesados_mimico",), "species_count:4"),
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
                ("nodos_y_malla_sinaptica", 0, 0, (), "act_2"),
                ("injerto_y_viaje_micorrizal", 2, 0, ("nodos_y_malla_sinaptica",), "milestone:bio_extractor"),
                ("acustica_micorrizal_senuelo", 4, 0, ("injerto_y_viaje_micorrizal",), "act_3"),
                ("mesa_investigacion_sinaptica", 0, 2, ("nodos_y_malla_sinaptica",), "milestone:synaptic_bench"),
                ("simbiosis_mutagenos", 2, 2, ("mesa_investigacion_sinaptica",), "milestone:synthesized_biotech"),
                ("cisma_y_diplomacia_quimica", 4, 2, ("simbiosis_mutagenos",), "strain_count:1"),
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
        unlock_gate="milestone:bio_extractor",
        entries=_place(
            pool,
            [
                ("armadura_quitina_reactiva", 0, 0, (), "milestone:chitin_evolved"),
                ("arsenal_tactico_completo", 2, 0, ("armadura_quitina_reactiva",), "milestone:synthesized_biotech"),
                ("reliquias_endgame", 4, 0, ("arsenal_tactico_completo",), "milestone:hive_core_defeated"),
                ("bastion_defensivo", 2, 2, ("armadura_quitina_reactiva",), "milestone:station_upgraded"),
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
        unlock_gate="act_2",
        entries=_place(
            pool,
            [
                ("generacion_overworld_ruido", 0, 0, (), "act_2"),
                ("micelio_profundo_y_biomas", 2, 0, ("generacion_overworld_ruido",), "deep_mycelium"),
                ("megaestructuras_santuario_ciudadela", 4, 0, ("micelio_profundo_y_biomas",), "deep_mycelium"),
                ("homeostasis_dimensional", 2, 2, ("micelio_profundo_y_biomas",), "deep_mycelium"),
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
                ("ciclos_de_la_colmena", 0, 0, (), "post_matriarch"),
                ("enclaves_expediciones", 2, 0, ("ciclos_de_la_colmena",), "post_matriarch"),
                ("sinergias_ecosistemicas_endgame", 4, 0, ("enclaves_expediciones",), "post_matriarch"),
            ],
        ),
    )

    ch8 = CodexChapter(
        id="economia_referencia",
        number=8,
        title=lt("Guía de Campo y Secretos", "Field Guide & Secrets"),
        subtitle=lt(
            "Catálogo, recetas, oficios, 8 secretos y logros de campaña",
            "Catalog, recipes, trades, 8 secrets & campaign advancements",
        ),
        icon_item="mycelialmind:mycelial_codex",
        unlock_gate="always",
        entries=_place(
            pool,
            [
                ("catalogo_bloques_items", 0, 0, (), "milestone:bio_scanner"),
                ("recetas_36_datapack", 2, 0, ("catalogo_bloques_items",), "milestone:synaptic_bench"),
                ("vanilla_brew_compost_trades", 4, 0, ("catalogo_bloques_items",), "milestone:bio_scanner"),
                ("logros_30_advancements", 0, 2, (), "always"),
                ("secretos_pistas_seguras", 2, 2, ("logros_30_advancements",), "secret_hint"),
                ("secretos_revelaciones_spoiler", 4, 2, ("secretos_pistas_seguras",), "secret_spoiler"),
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

    ch10 = CodexChapter(
        id="apendice_tecnico",
        number=10,
        title=lt("Apéndice Técnico (Creativo / OP)", "Technical Appendix (Creative / OP)"),
        subtitle=lt(
            "Tablas de botín, ecosistema de mods, configuración, Red v31 y /mycelial",
            "Loot tables, mod ecosystem, config, Net v31 & /mycelial",
        ),
        icon_item="mycelialmind:bio_scanner",
        unlock_gate="admin",
        entries=_place(
            pool,
            [
                ("botin_48_tablas", 0, 0, (), "admin"),
                ("redstone_y_ecosistema_mods", 2, 0, ("botin_48_tablas",), "admin"),
                ("configuracion_cliente_servidor", 4, 0, ("redstone_y_ecosistema_mods",), "admin"),
                ("comandos_red_y_verificacion", 6, 0, ("configuracion_cliente_servidor",), "admin"),
            ],
        ),
    )

    if pool:
        raise AssertionError(f"Unplaced Codex entries remained after restructuring: {sorted(pool)}")

    return CodexBook(
        id="mycelial_codex",
        title=lt("Códice de la Colmena Viva", "Codex of the Living Hive"),
        subtitle=lt(
            "Guía viva progresiva de Mycelial Mind (9 Capítulos + Apéndice Técnico)",
            "Progressive Living Guide of Mycelial Mind (9 Chapters + Technical Appendix)",
        ),
        tooltip=lt(
            "Guía progresiva del jugador con Red Sináptica, Bestiario, Biotecnología, Homeostasis, Colonia y Engramas.",
            "Progressive player guide with Synaptic Web, Bestiary, Biotech, Homeostasis, Colony & Engrams.",
        ),
        icon_item="mycelialmind:bio_scanner",
        chapters=(ch1, ch2, ch3, ch4, ch5, ch6, ch7, ch8, ch9, ch10),
    )
