---
name: mycelial-sound-studio
description: >-
  ACTIVA cuando sintetices, valides o sincronices efectos de sonido procedurales
  (.ogg mono 44100 Hz) en scripts/sound_studio/, sounds.json, subtítulos,
  ModSounds.java o acústica OpenAL EFX en client/audio/.
---

# Estudio Procedural de Audio y Motor OpenAL EFX v9

Genera, mezcla y audita acústicamente todos los efectos propios (`mycelialmind:*`) en **Ogg Vorbis mono `44100 Hz` (`ffmpeg -c:a libvorbis -q:a 6`)** con 5 motores de síntesis orgánica/física (`numpy` + `scipy.signal` + CUDA, 100% original, cero redirecciones vanilla) y acústica espacial nativa **OpenAL EFX en vivo** (`client/audio/`).

- **Catálogo completo de módulos Python, DSP, mastering, OpenAL EFX y notas Vorbis:** [references/sound-catalog.md](references/sound-catalog.md)

## 1. Resumen de Inventario

- **226 eventos (`ModSounds`)** y **`596` `.ogg` mono** (`1..4` variaciones, `attenuation_distance` `8..64`).
- **6 IRs** en `scripts/sound_studio/irs/*.wav` y **95 stems** en `scripts/sound_studio/ai_stems/`.
- **25 pruebas `unittest`** en `scripts/sound_studio/tests/test_sound_studio.py`.
- **14 tests JUnit** en `AcousticPhysicsEngineTest` y **12 tests loopback** en `OpenAlEfxLoopbackTest`.
- **9 camas reactivas** + micro-emisores espaciales 3D + `/mycelial audio [status|test <sound_id>]`.

## 2. Invariantes Obligatorios

1. **Mono `44100 Hz` estricto (`channels == 1`):** `build_sounds.py --check` verifica la cabecera Vorbis ID de los `596` `.ogg` y purga huérfanos. Conversión atómica PCM16 a `ffmpeg -c:a libvorbis -q:a 6 -ac 1 -ar 44100 -f ogg`.
2. **Límites acústicos y cero sonidos vanilla:** `true_peak_dbfs <= -0.25`, `peak_dbfs <= -0.25`, `|dc_offset| <= 0.01`, bordes `< 0.02`, `loop_seam_delta <= 0.025` en los **11 `SEAMLESS_LOOP_IDS`**, correlación `< 0.85` (`worst_corr < 0.55`), `psychoacoustic_masking.ok == True` y `stem_qc_summary.ok == True`. Prohibido `"type": "event"` en `sounds.json` y **cero `SoundEvents.*` / `SoundType.*`** en `src/main/java/`.
3. **Sincronización si cambia el catálogo:** si varía el número de eventos (`226`) o `.ogg` (`596`) en `catalog.py`, actualizar `ModSounds.java`, `MycelialCommands.verifyPolish`, `MycelialGameTests.*`, `scripts/codex_studio/content_part3.py` y `scripts/mcp/test_server.py`.

## 3. Flujo Recomendado

1. **Vía FastMCP `CodeMode` (`mycelial-mind-dev`):**
   - `await call_tool("run_sound_studio", {"check_only": False, "changed_only": True, "check_baseline": True, "run_tests": True})`
   - `await call_tool("audit_sound_masking", {"top_n": 12})` e `inspect_sound_event(sound_id=...)`.
   - `await call_tool("audit_mod_assets", {})` (`sounds_json_count == 226`, `ogg_files_count == 596`, `missing_sound_files == []`, `vanilla_event_redirects == 0`, `audio_quality_ok == True`).
2. **Previsualización humana local:** abrir `scripts/sound_studio/exports/sound_audition.html`.
3. **Fallback por CLI:**
   ```powershell
   python scripts/sound_studio/build_sounds.py --all --update-baseline --check
   python -m unittest scripts/sound_studio/tests/test_sound_studio.py -v
   ```

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/mycelial-sound-studio`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "mycelial-sound-studio"})` (o `run_sound_studio(check_only=True)`, `audit_sound_masking()`, `inspect_sound_event()`).
