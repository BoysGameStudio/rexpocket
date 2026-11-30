# Terminal fonts

Open the home screen's Settings → Terminal font to choose a font. The default remains system monospace. Only terminal output changes; the rest of the app uses its existing UI fonts. The scrollable picker includes a live sample of the active font, Latin letters, Chinese and Nerd icons.

| Font | Download | Icons |
| --- | --- | --- |
| System monospace | None | Device-dependent |
| JetBrains Mono | About 1 MB | Not the full Nerd icon set |
| LXGW Bright Code GB | About 30 MB | Not the full Nerd icon set |
| JetBrains Mono Nerd Font | About 10 MB | Nerd Fonts 3.4.0 |
| Fira Code Nerd Font | About 5 MB | Nerd Fonts 3.4.0 |
| Hack Nerd Font | About 11 MB | Nerd Fonts 3.4.0 |
| Meslo LGL Nerd Font | About 11 MB | Nerd Fonts 3.4.0 |

Use a Nerd Font for prompt/file icons such as U+F07B, U+E718 and U+F024B. Remote connections transmit terminal content, not fonts installed on the host. Each Nerd Font uses the Mono variant to fit icons to the terminal grid. Fira Code has regular and bold faces (italic is synthesized); LXGW Bright Code GB has regular and italic faces (bold is synthesized); the other downloadable families have all four styles.

If Chinese characters still look too far apart after selecting a Latin monospace font, try **LXGW Bright Code GB**. It includes Chinese glyphs in a calligraphic design, with half-width Latin and full-width Chinese advances from the same family. It downloads two unmodified files from the upstream LXGW repository at a pinned commit with individual SHA-256 checks. The complete upstream license is included in `app/src/main/assets/licenses/LXGWBrightCode-OFL.txt`. See [Chinese terminal spacing](cjk-font-spacing.md) for measurements, limitations and a separate comparison build.

Selecting JetBrains Mono downloads its regular, bold, italic and bold italic faces once, about 1.1 MB in total. Downloads come directly from the JetBrains Mono repository on GitHub at a pinned commit, with a SHA-256 check for each file. No font binaries are bundled in the APK. The SIL Open Font License is included in `app/src/main/assets/licenses/JetBrainsMono-OFL.txt`.

Nerd Font files come from the pinned Nerd Fonts 3.4.0 commit, also checked individually against SHA-256. Sources, styles, checksums and cache versions live in `data/FontCatalog.kt`. Font licenses and the Nerd Fonts attribution/license list are included in `app/src/main/assets/licenses/`. Each family has its own verified cache. Existing JetBrains Mono downloads and the previous boolean font preference migrate without downloading again.

The complete verified family is saved in private application files and the selection in preferences. After downloading, it works offline, including after restarting the app or switching to system monospace and back. A failed or incomplete download keeps the previous selection; tap the font again to retry. Network access to GitHub is needed for the first download.

On Android 10+, a custom font family uses the downloaded styles and Android resolves missing styles. Android 8–9 uses the downloaded regular face with synthetic styles. JetBrains Mono does not include Chinese glyphs; its Chinese output uses Android font fallback. LXGW Bright Code GB supplies its covered Chinese glyphs directly, with a 0.5 em ASCII advance and a 1 em Chinese advance. Unsupported characters still use fallback.

## Why offer a separate monospace font?

RexPocket's terminal view measures `M` in the chosen typeface for the cell width and draws each cell at `column * cellWidth`; the default is `Typeface.MONOSPACE`. A device font substitution that resolves to a proportional face can therefore produce large gaps after narrow glyphs, even though ordinary UI text looks normal.

Issue #3 reports this on a Samsung Galaxy S10 running Android 12. The reporter confirmed that the first test build, with bundled JetBrains Mono, fixed the spacing. The actual runtime system font mapping has not been captured, so the OEM substitution mechanism remains a hypothesis rather than a verified device-wide diagnosis. The downloadable font provides the same independent fixed-width font choice without including its binaries in each APK.

The code: `TerminalView.measureFont` (cell measurement) and `TerminalView.drawText` (cell drawing) in `app/src/main/java/me/leaver/rexpocket/terminal/`.

## Validation

```sh
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

The download store's tests cover verified offline reuse, checksum rejection, interrupted-download retry, corruption repair, abandoned partial downloads, and missing family members.

Additional tests check independent family caches, files larger than 1 MB, unique catalog IDs/styles, and legacy cache compatibility. On a device, select each Nerd Font, check the icon preview and remote prompt, switch families, restart offline, and check regular/bold/italic output. On Android 8–9, verify synthetic styles too.

Device regression checks for the settings version:

1. On the S10, compare the same terminal pane at the same font size before and after selecting JetBrains Mono. Check `Explored`, `ManagedActionBase`, Chinese, regular/bold/italic styles, selection alignment, wrapping, resizing and reconnecting.
2. Restart offline, then switch to system monospace and back. The downloaded family should remain usable without a request.
3. Start a first download without network access. It should report failure without changing the active font; reconnect and retry.

The reporter has verified the initial bundled-font workaround. These checks for the subsequent settings/download UI still need device validation.
