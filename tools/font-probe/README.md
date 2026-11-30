# Native Android font acceptance probe

This standalone Java project measures the font-loading and drawing assumptions behind RexPocket's optional CJK font change. It does not depend on, build, or modify the application. The output is a **Robolectric native graphics test on a host computer using Android API 35**, not a screenshot of RexPocket or the user's Android device.

## Reproduce the two-font comparison

Requirements: JDK 17, the repository Gradle wrapper (8.14.3), Python 3.8 or newer, `curl`, and an installed Android SDK platform providing `android.jar` from API 35 or newer. Run the commands from this directory. No Android emulator, Android Gradle plugin, or physical device is required. The recorded run used Linux x86-64.

```sh
python3 prepare_probe.py --font-root fonts
../../gradlew --no-daemon --max-workers=1 \
  -PandroidJar=/absolute/path/to/Android-SDK/platforms/android-35/android.jar \
  -PfontRoot=fonts test
```

`prepare_probe.py` downloads six immutable official font files and two official AndroidX AAR dependencies, verifies their SHA-256 hashes, and extracts the AARs' `classes.jar` files. It does not modify the fonts. Existing files are reused only after their hashes match. All source URLs and expected hashes are in the script; no font binaries need to be checked into a repository. Network access is needed for the first run, including Gradle and Robolectric's Android API 35 runtime downloads. Normal verified TLS remains enabled.

Set `JAVA_HOME` and `PATH` for the JDK and Gradle installation in the usual way. API 35 is explicitly selected by the test even if the compile-time `android.jar` comes from a newer platform. With JDK 17, Robolectric may warn that its optional API 36/37 configurations require Java 21; those configurations are not requested or run here. For an independent cache, set `GRADLE_USER_HOME` to a writable directory before running Gradle.


## Pinned inputs

| Input | Official source and version |
|---|---|
| Robolectric | [4.18.1 release](https://github.com/robolectric/robolectric/releases/tag/robolectric-4.18.1), cross-checked against [Maven Central metadata](https://repo.maven.apache.org/maven2/org/robolectric/robolectric/maven-metadata.xml) |
| JetBrains Mono | [Commit 19371302b95d218af43299bce79ddbddd0bc364d](https://github.com/JetBrains/JetBrainsMono/tree/19371302b95d218af43299bce79ddbddd0bc364d/fonts/ttf), Regular, Bold, Italic, and BoldItalic, matching the application's four-face catalog |
| LXGW Bright Code GB | [Commit 6e94742c2d741e77dafdb11322f4c64b4ea3058a](https://github.com/lxgw/LxgwBright-Code/tree/6e94742c2d741e77dafdb11322f4c64b4ea3058a/LxgwBrightCodeGB), Regular and Italic, from release 26.10.22 |
| AndroidX test monitor | [1.8.0 AAR from Google Maven](https://dl.google.com/dl/android/maven2/androidx/test/monitor/1.8.0/monitor-1.8.0.aar) |
| AndroidX espresso idling resource | [3.7.0 AAR from Google Maven](https://dl.google.com/dl/android/maven2/androidx/test/espresso/espresso-idling-resource/3.7.0/espresso-idling-resource-3.7.0.aar) |

The fonts retain their upstream licenses. See JetBrains Mono's [OFL.txt](https://github.com/JetBrains/JetBrainsMono/blob/19371302b95d218af43299bce79ddbddd0bc364d/OFL.txt) and LXGW Bright Code's [OFL.txt](https://github.com/lxgw/LxgwBright-Code/blob/6e94742c2d741e77dafdb11322f4c64b4ea3058a/OFL.txt). This probe downloads the unmodified files for testing; a distributor must preserve the applicable copyright and license notices.

## Method

The JUnit test uses `@Config(sdk = 35)` and `@GraphicsMode(GraphicsMode.Mode.NATIVE)`. The recorded output confirms `org.robolectric.shadows.ShadowNativePaint`, not the legacy graphics implementation. Font files are loaded with Android `Font`, `FontFamily`, and `Typeface.CustomFallbackBuilder(...).setSystemFallback("sans-serif")`, matching the application's modern Android loading path.

All paints use antialiasing and `setSubpixelText(true)`. The base test uses 32 px and tests regular, bold, italic, and bold italic through `Typeface.create`. JetBrains Mono supplies all four native faces. LXGW supplies Regular and Italic; the requested bold styles use Android's synthesis. `Paint.isFakeBoldText()` alone does not report all internal typeface synthesis, so the raw font path, visible output, and advances are also retained.

For each family and style, the probe records:

- Complete ASCII run advances, including repeated `M`, repeated `i`, digits, the full ASCII alphabet, printable punctuation, operators, and mixed strings. Each advance is compared with the string's terminal-column count multiplied by the regular face's `measureText("M")`.
- Individual CJK and full-width punctuation advances, compared with two regular grid cells.
- `Paint` font metrics, text bounds, and actual selected glyph font files from `TextRunShaper`.
- Box drawing, block characters, emoji fallback, and a combining-accent sample.

For LXGW, 17, 24, 31, and 48 px additionally measure all four requested styles, the same ASCII runs, and the same CJK samples. Those sizes add measurements only; the exported visual comparisons remain at 32 px.

The PNG generator uses native `Bitmap`/`Canvas` and a small drawing helper modeled on the application's relevant rules: ASCII runs draw together; other sample graphemes are placed on fixed cells; an over-wide glyph is clipped and shrunk horizontally only when its advance exceeds the allowed cells by more than 2%; cell height is `ceil(descent - ascent)` from the regular face. The helper's character-width classification covers the displayed samples and is not a replacement for the application's terminal engine or complete Unicode grapheme handling. Neither PNG is an application screenshot.

## Recorded result

The native API 35 test completed successfully. At 32 px, the maximum absolute ASCII-run advance error was **0 px for every tested style** in each family.

| Family | Regular grid width | CJK advance | Two grid cells | Computed row height |
|---|---:|---:|---:|---:|
| JetBrains Mono, all four native faces, plus Android CJK fallback | 19 px | 32 px | 38 px | 43 px |
| LXGW Bright Code GB, Regular + Italic | 16 px | 32 px | 32 px | 37 px |
| Sarasa Fixed SC, four faces, optional diagnostic input | 16 px | 32 px | 32 px | 40 px |
| Noto Sans Mono CJK SC, Regular + Bold, optional diagnostic input | 16 px | 32 px | 32 px | 47 px |

In this environment JetBrains Mono's CJK fallback advances by 32 px but is placed every 38 px, leaving 6 px of additional advance spacing. LXGW removes that particular mismatch at 32 px by supplying CJK glyphs whose advances match two Latin cells. This does not remove the glyphs' designed side bearings.

The extra LXGW sizes gave identical results across regular, bold, italic, and bold italic:

| Text size | Regular and styled `M` advance | Two cells | CJK advance | CJK advance minus two cells | Maximum absolute ASCII-run error |
|---|---:|---:|---:|---:|---:|
| 17 px | 9 px | 18 px | 17 px | -1 px | 0 px |
| 24 px | 12 px | 24 px | 24 px | 0 px | 0 px |
| 31 px | 16 px | 32 px | 31 px | -1 px | 0 px |
| 32 px | 16 px | 32 px | 32 px | 0 px | 0 px |
| 48 px | 24 px | 48 px | 48 px | 0 px | 0 px |

Thus native advance rounding still leaves a 1 px difference at the two odd sizes tested, even with subpixel text enabled. No accumulated ASCII-run drift was observed in these samples. These measurements do not establish an upper bound for every size or Android implementation.

`TextRunShaper` confirms that LXGW's Chinese glyphs use its own Regular/Italic TTF files. Emoji uses Android's `NotoColorEmoji.ttf` fallback. At 32 px, normal-style LXGW and Sarasa box borders are visually continuous in the native Canvas output. LXGW's normal `│` bounds are 37 px high, matching the 37 px computed row height; Noto's are 32 px high against a 47 px row and its vertical borders are visibly interrupted. Requested LXGW bold is visibly heavier while preserving the measured advances.

These results support LXGW as an **optional** CJK font choice for the existing renderer. They do not establish behavior for every Unicode character, every text size, Android API 26-28's older loading path, API 29 specifically, the user's OEM fonts, or the real application on a device. LXGW has a calligraphic Chinese style and is not the full Nerd Font variant.

## Outputs and minimal source package

- `results/jetbrains-lxgw-comparison-api35.png`: 1500 × 800 two-panel comparison of the current baseline and proposed optional font, rendered directly by the same Canvas function as the diagnostic image.
- `results/native-canvas-comparison-api35.png`: all available diagnostic families. A fresh minimal run contains only JetBrains Mono and LXGW.
- `results/measurements.tsv`: raw 32 px measurements and actual glyph font paths. Absolute paths identify local inputs and runtime fallback files; they are not additional dependencies.
- `results/lxgw-size-summary.tsv`: extra-size measurements for all four requested styles. Style numbers are 0 regular, 1 bold, 2 italic, 3 bold italic.
- `results/font-metrics.txt`: native Paint implementation and per-style metrics.
- `build/test-results/test/TEST-NativeFontProbeTest.xml`: JUnit execution result. Passing indicates the native probe ran and generated outputs; the numerical suitability assessment is recorded above rather than encoded as universal assertions.

The reproducible source package consists of `README.md`, `settings.gradle`, `build.gradle`, `gradle.properties`, `prepare_probe.py`, and `src/test/java/NativeFontProbeTest.java`. Do not include Gradle caches, build outputs, downloaded fonts, or extracted dependency binaries in a source commit.

The recorded diagnostic run also had Sarasa Fixed SC 1.0.44 Regular/Bold/Italic/BoldItalic under `sarasa/` and Noto Sans Mono CJK SC Regular/Bold at the font-root top level. The probe detects these optional families by filename and includes them only when present. They are not required or downloaded by the minimal reproduction script; the baseline/LXGW comparison is independently reproducible from its pinned inputs.
