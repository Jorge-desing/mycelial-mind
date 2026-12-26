# Mycelial Mind Design System: Laboratorio Bio-Sinaptico Abisal

> Reading this as: Diegetic bio-horror & synaptic biotechnology UI for survival/tactical Minecraft players and local studio diagnostics, in an **Abyssal Bio-Synaptic Laboratory** visual language, `Dial: ENERGY 2 / RHYTHM 2 / MOTION 1`.

## 1. Dials & Identity

- **ENERGY 2 (Balanced):** Crisp abyssal slate-chitin surfaces with high-legibility warm mycelial bone typography and restrained bioluminescent cues.
- **RHYTHM 2 (Structured with deliberate focal breaks):** Clear focal hierarchy per screen (active synthesis chamber, active mutator grid, or threat telemetry header) separated from secondary controls by `1px` structural hairlines instead of nested bordered boxes.
- **MOTION 1 (Calm):** Punctual feedback on interaction and transitions only; continuous sine pulses and slide animations are disabled whenever `reducedUiMotion` (Minecraft) or `@media (prefers-reduced-motion: reduce)` (web studios) is active.

## 2. Measured Color Palette (`R-01`, `R-25`, `R-29`)

Capped at 3 neutral/structural surface & ink families + 1 primary bioluminescent accent (`#72EFDD`), plus semantic status/focus markers:

```css
:root {
  --surface-base: #0B1117;
  --surface-elevated: #111B24;
  --surface-inset: #080D12;
  --surface-active: #162733;
  --surface-hover: #15222E;
  --surface-slot: #0E1720;

  --text-primary: #F2EFE9;
  --text-secondary: #C9D4DC;
  --text-muted: #94A6B4;

  --border-subtle: #5D768A;
  --border-panel: #4FB3BF;
  --border-hover: #8AA8BE;
  --border-focus: #FFD166;
  --divider-hairline: rgba(93, 118, 138, 0.40);

  --accent-cyan: #72EFDD;
  --accent-amber: #FFD166;
  --accent-coral: #FF9B71;
  --status-success: #7AE582;
  --status-warning: #FFD166;
  --status-danger: #FF7A90;
}
```

### Verified WCAG 2.x Contrast Ratios

| Token | Hex | On `SURFACE_BASE` (`#0B1117`) | On `SURFACE_ELEVATED` (`#111B24`) | On `SURFACE_ACTIVE` (`#162733`) | Bar |
| --- | --- | --- | --- | --- | --- |
| `TEXT_PRIMARY` | `#F2EFE9` | 16.58:1 | 15.10:1 | 13.38:1 | 4.5:1 PASS |
| `TEXT_SECONDARY` | `#C9D4DC` | 12.40:1 | 11.29:1 | 10.00:1 | 4.5:1 PASS |
| `TEXT_MUTED` | `#94A6B4` | 7.36:1 | 6.70:1 | 5.94:1 | 4.5:1 PASS |
| `ACCENT_CYAN` | `#72EFDD` | 13.39:1 | 12.19:1 | 10.80:1 | 4.5:1 PASS |
| `ACCENT_AMBER` / `BORDER_FOCUS` | `#FFD166` | 13.10:1 | 11.93:1 | 10.57:1 | 4.5:1 / 3.0:1 PASS |
| `ACCENT_CORAL` | `#FF9B71` | 9.20:1 | 8.44:1 | 7.42:1 | 4.5:1 PASS |
| `STATUS_SUCCESS` | `#7AE582` | 11.55:1 | 10.52:1 | 9.32:1 | 4.5:1 PASS |
| `STATUS_DANGER` | `#FF7A90` | 7.77:1 | 7.08:1 | 6.27:1 | 4.5:1 PASS |
| `BORDER_SUBTLE` | `#5D768A` | 4.10:1 | 3.74:1 | 3.31:1 | 3.0:1 PASS |
| `BORDER_PANEL` | `#4FB3BF` | 7.82:1 | 7.12:1 | 6.31:1 | 3.0:1 PASS |
| `BORDER_HOVER` | `#8AA8BE` | 7.45:1 | 6.78:1 | 6.01:1 | 3.0:1 PASS |

## 3. One-Line Rationale per Design Decision (`R-31`)

- **Color (`#0B1117` + `#F2EFE9` + `#72EFDD`):** Deep chitin-slate surfaces eliminate generic AI purple-neon while letting bioluminescent cyan telemetry read immediately against dark cave/dungeon backgrounds.
- **Layout:** Each screen isolates one focal area (synthesis chamber, mutator grid, nexus roster, or radar canvas) separated from secondary controls by `1px` hairlines instead of nested bordered boxes.
- **Typography:** Minecraft screens use proportional `drawScaledText` with `TEXT_PRIMARY`/`TEXT_SECONDARY` bone/slate ink; studio HTML galleries pair system-ui readable prose with monospace only on technical IDs and timings.
- **Spacing:** Outer frame padding (`10–12px`) is wider than internal row gaps (`4–6px`) so groups read by proximity rather than extra container borders.
- **Cards & Tabs:** Active cards and tabs carry both a structural `2–3px` cyan bar/underline and `[x]`/`[ ]` or text state markers, never relying on color alone.
- **Motion:** Transitions and highlights are subtle and strictly gated by `MycelialClientConfig.isReducedUiMotion()` and `@media (prefers-reduced-motion: reduce)`.
