# Chinese terminal spacing: diagnosis and test build

This change adds **LXGW Bright Code GB** as an optional terminal font. Its Latin and Chinese
glyphs come from the same family, with one-cell and two-cell advances that match. It does not
change the terminal's character widths, cursor positions, selection, or horizontal glyph scaling.

The investigation starts at RexPocket `63016256a9826ebd52884ee4e3c327a7251498e3` (0.1.11).
The measurements below distinguish source inspection and font-file measurements from native
Android rendering and user-reported device feedback. On 2026-11-30, the reporting user confirmed
that the CI preview substantially improved Chinese spacing on their device.

## Why switching between Latin fonts can leave Chinese gaps

`TerminalView.measureFont()` sets the width of one column to `Paint.measureText("M")`.
Ghostty marks a usual Chinese character as two columns, so successive Chinese characters begin
at intervals of twice that width. The current renderer shrinks a glyph that exceeds its allotted
width; it does not enlarge a narrower fallback glyph.

The pinned JetBrains Mono Regular has a 0.6 em Latin advance and no Chinese glyphs. Its Chinese
glyphs therefore come from Android fallback fonts, while the two-column interval remains 1.2 em.
If a fallback Chinese glyph has a 1 em advance, this leaves 0.2 em of extra advance per character.
That is a conditional explanation, not a measurement of a particular phone's fallback font.

The new font has a 0.5 em Latin advance and a 1 em Chinese advance. Both values come from the
same font, so a covered Chinese glyph's advance equals its two-column allocation. Ordinary
glyph side bearings, full-width punctuation whitespace, and unsupported-character fallback
still exist. Chinese characters correctly continue to occupy two columns.

## Font choice and provenance

The files are unmodified upstream fonts from
[LXGW Bright Code release 26.10.22](https://github.com/lxgw/LxgwBright-Code/releases/tag/26.10.22),
pinned to commit `6e94742c2d741e77dafdb11322f4c64b4ea3058a`.

| File | Bytes | SHA-256 |
| --- | ---: | --- |
| `LXGWBrightCodeGB-Regular.ttf` | 14,300,584 | `9924ab140a61f29e50bb1084f7cd4d2d140b5d4f4c408a024b7662190bcac2ba` |
| `LXGWBrightCodeGB-Italic.ttf` | 15,372,404 | `4e3f5fd383abff613b52e07e2869c497c58fab9773faf34626e6aff03ebdc822` |

The first download is 29,672,988 bytes, displayed as about 30 MB. Each file fits the existing
16 MiB limit. The existing staged, SHA-256-verified installation and offline cache are reused.
The font has its own cache version; existing JetBrains Mono and Nerd Font cache keys are preserved.
The complete upstream [license](../app/src/main/assets/licenses/LXGWBrightCode-OFL.txt) is bundled.

This is a calligraphic Chinese design, not a sans-serif replacement for Sarasa. It includes
Regular and Italic files; Android supplies synthesized bold styles. It does not include a full
Nerd Font icon set. Existing Nerd Font choices remain available for icon-heavy prompts.

Other candidates were also measured:

- Noto Sans Mono CJK SC has the required 1:2 Latin/Chinese ratio, but its box-drawing characters
  have two-cell advances and its declared line height differs substantially from their ink extent.
- Sarasa Fixed SC 1.0.44 has matching widths, native bold and italic styles, more CJK coverage,
  and box glyphs designed for its line metrics. It is a stronger terminal typography candidate.
  Its official release distributes a 7z archive rather than the raw font files supported by this
  app's downloader. Adding archive decoding or maintaining a separate font distribution is outside
  this patch. This is a distribution tradeoff, not a claim that LXGW is typographically superior.

## Measurements and limitations

Actual upstream files were parsed with fontTools. In both new font files:

- All 95 printable ASCII characters have advance 1000 at 2000 units per em.
- Covered characters in the tested CJK ideograph blocks have advance 2000.
- The main CJK block contains 18,430 covered code points, Extension A 748, and Extension B 850.
  These are counts within Unicode blocks, not a promise of complete Chinese coverage.
- `─│┌┐└┘█░` have one-cell advances.
- All 9,025 printable ASCII adjacent pairs retained their summed advances in the independent
  Pillow/RAQM/HarfBuzz shaping check. Additional number, operator, and mixed-language runs did too.

Static metrics alone do not prove Android rendering. In particular, the vertical extent of LXGW's
box glyphs differs from its line metrics, and its italic box glyphs have horizontal overhang.
The renderer does not clip ordinary one-cell glyphs to individual rows; it clips only its
over-wide-glyph shrink path. Font bounds alone therefore do not establish how visible a join or
overhang will be. Android `Paint`/`Canvas` checks and a device visual comparison are separate gates.

The font picker includes Chinese sample text so its glyph design can be seen before returning
to the terminal. That Compose text is a font preview, not a terminal-grid spacing measurement.

### Native Android graphics probe

A separate host test ran **Robolectric 4.18.1, Android API 35, native graphics**. It used
`Font.Builder`, `Typeface.CustomFallbackBuilder`, the same `sans-serif` fallback and subpixel
`Paint` setting as the app, and `Canvas` drawing on a terminal-style grid. It is not an emulator
screenshot or an execution of the full RexPocket UI on a phone.

The [standalone probe](../tools/font-probe/README.md) contains the pinned input downloader and
the reproducible Java test; it is not part of the app's normal build dependencies.

![Native Android graphics comparison at 32 px on the host](cjk-font-probe-api35.png)

At 32 px text size:

| Measurement | JetBrains Mono + Android fallback | LXGW Bright Code GB |
| --- | ---: | ---: |
| One Latin column (`M`) | 19 px | 16 px |
| Two-column allocation | 38 px | 32 px |
| Tested Chinese character advance | 32 px | 32 px |
| Extra allocated advance | 6 px | 0 px |
| Cell height from actual font metrics | 43 px | 37 px |

`TextRunShaper` identified JetBrains Mono's Chinese glyphs as coming from Android's
`NotoSansCJK-Regular.ttc`; the new family's Chinese glyphs came from the actual LXGW files.
All four requested styles retained the regular grid's ASCII run widths. The probe loaded all
four native JetBrains Mono styles and the two LXGW styles, including Android's synthesized bold.
The exported 32 px comparison showed tighter Chinese spacing, visible bold, continuous regular
box borders, and working system emoji fallback. Noto Mono's regular box borders showed gaps in
the same comparison, supporting its rejection for this patch.

Additional LXGW measurements cover 17, 24, 31 and 48 px in all four styles. At 17 and 31 px,
Android's pixel quantization left **1 px** between the Chinese advance and its two-column
allocation; at 24, 32 and 48 px they matched. ASCII runs retained their expected widths in every
tested case. Thus a matching font removes the large family-mismatch gap in this test, but does
not promise mathematically zero extra advance at every pixel size or on every device.
The [multi-size measurements](cjk-font-probe-sizes.tsv) retain the per-style results.

## Build and install a separate comparison app

```sh
./gradlew -PcjkPreview=true :core:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

The debug APK is produced under `app/build/outputs/apk/debug/`. With this property its application
ID is `me.leaver.rexpocket.cjkpreview`, its launcher label is **RexPocket**, and its
version ends with `-cjk-preview`. It installs alongside the upstream app and has separate saved
hosts and settings. Add the same host in this comparison app, then choose **Terminal font →
LXGW Bright Code GB** and wait for the two files to finish downloading.

The optional property affects only debug builds. Automatic upstream update checks and the update
settings are disabled in this separate comparison build: upstream APKs cannot update its separate
application ID. Normal debug and release builds retain the existing update behavior.

### Recorded build verification

The full command above completed successfully on 2026-11-30. Host and Android arm64 Ghostty JNI
libraries were built from the pinned source; no native build tasks were excluded.

| Check | Result |
| --- | --- |
| Core tests | 130 passed; 20 integration tests skipped because no Rex/SSH endpoint was configured |
| App tests | 71 passed, including 13 font catalog/download tests and 25 native terminal-session tests |
| Android Lint | 0 errors, 31 warnings, 1 hint; no findings in the changed font classes |
| Preview APK identity | `me.leaver.rexpocket.cjkpreview`, version `0.1.11-cjk-preview`, label `RexPocket CJK Preview` |
| APK signature | Android debug signature verified |
| Native alignment | ZIP and all arm64 ELF LOAD segments pass 16 KiB alignment checks |

The original local comparison APK, with the longer launcher label recorded above, is
34,188,055 bytes. Its SHA-256 is
`b575b80ec264d912900baecbda5f6d4c58623a8f0454bf1386221af36d2e664b`.
It requires an arm64 Android device on Android 8 or newer. Subsequent GitHub CI builds have their
own checksums and build metadata. The reporting user has confirmed improved spacing in the first
CI preview; the checklist below covers additional visual and interaction cases that were not
individually confirmed in that feedback.

## Device acceptance

At the same font size, compare JetBrains Mono and LXGW Bright Code GB using this shell output:

```sh
printf '%s\n' \
  '|01234567890123456789|' \
  '|MMMMMMMMMMMMMMMMMMMM|' \
  '|iiiiiiiiiiiiiiiiiiii|' \
  '|中中中中中中中中中中|' \
  '|中文测试中文测试中文|' \
  '|ab中文cd测试efghijkl|' \
  '┌────────────────────┐' \
  '│中文测试中文测试中文│' \
  '│中文测试中文测试中文│' \
  '└────────────────────┘'
printf '\033[1m粗体中文 Bold 0123\033[0m\n'
printf '\033[3m斜体中文 Italic 0123\033[0m\n'
printf '\033[1;3m粗斜体中文 BoldItalic 0123\033[0m\n'
printf '%s\n' '全角标点：，。！？（）「」' '图标与表情：📁 😀'
```

The first ten lines are each 22 terminal columns. Within each selected font, the right-hand
markers should align, including in a copied selection. Across different fonts the grid itself
becomes narrower, so the marker's pixel position is expected to change. Check that Chinese text
has less extra space, the cursor and selection still agree with the text, bold/italic do not
move later columns, box joins remain usable, and switching fonts updates terminal wrapping.
Then restart offline and verify the chosen font is still available.

A successful build or a host rendering probe is not confirmation of the result on the user's
Android device. If this matched family still leaves large gaps in these exact output lines,
capture the selected font, app version, device/Android version, font size, and a screenshot before
changing the renderer. Actual spaces in program output and device-specific fallback behavior
remain distinguishable possibilities.
