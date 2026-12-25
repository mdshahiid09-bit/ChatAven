# 10 Nebula Synth UI Design System

## Locked Palette Tokens (`NebulaSynthTheme.kt`)

### Dark Mode (Default)
| Token | Hex | Usage |
|---|---|---|
| `VelvetVoid` | `#080510` | App canvas background with radial nebula glow |
| `NebulaGlass` | `#181228` | Cards, composer surface, modal sheets, drawer |
| `NebulaSurfaceHigh` | `#221A38` | Elevated tiles, selector pills, list rows |
| `VioletCore` | `#8B5CF6` | Primary buttons, active borders, user message bubble |
| `NovaRose` | `#EC4899` | Secondary accent, ribbon gradient, avatar gradient |
| `SkyGlow` | `#38BDF8` | Tertiary accent, tool trace links, ribbon highlight |
| `TextPrimary` | `#F5F3FF` | Primary copy |
| `TextMuted` | `#A297B8` | Secondary labels and empty-state hints |
| `GlassBorder` | `#33A78BFA` | Translucent 1dp glass card borders |
| `Success` | `#10B981` | Successful CI builds and diff additions |
| `Danger` | `#EF4444` | Stop generation button, offline banner, destructive actions |

### Matched Light Mode Counterpart
- `LightCanvas`: `#F6F4FC`
- `LightSurface`: `#FFFFFF`
- `LightSurfaceAlt`: `#EDE8FA`
- `LightText`: `#161028`
- `LightMuted`: `#5D5475`
- Toggleable in `SettingsScreen`.

## Shape & Corner Radii
- Glass cards & pre-auth container: `24dp`
- 2-row bottom composer: `28dp`
- Buttons, header menu/pencil cards, drawer items: `13dp`
- Attachment tiles & list cards: `18dp`

## Icon Policy (Zero Emojis)
- Every icon in ChatAven is drawn as a crisp vector in `ChatAvenIcons.kt` (`Menu`, `Pencil`, `Plus`, `SendArrow`, `StopSquare`, `Close`, `ArrowLeft`, `ArrowRight`, `ChevronDown`, `ChevronRight`, `Folder`, `Terminal`, `Plug`, `Shield`, `Photo`, `Camera`, `FileUpload`, `Download`, `Check`, `Sliders`, `Bell`, `Cloud`) plus the custom `ChatAvenRibbonMark`.
- `scripts/verify_no_emojis.py` fails CI if any emoji codepoint is added to source or resource files.
