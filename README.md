# kmp-product-flavors-ide-plugin

> IntelliJ Platform IDE companion plugin for [`kmp-product-flavors`](https://github.com/MobileByteLabs/kmp-product-flavors) — the Kotlin Multiplatform Gradle plugin that brings AGP-style product flavors to non-Android KMP targets.

[![Build](https://github.com/MobileByteLabs/kmp-product-flavors-ide-plugin/actions/workflows/build.yml/badge.svg)](https://github.com/MobileByteLabs/kmp-product-flavors-ide-plugin/actions/workflows/build.yml)
[![JetBrains Marketplace](https://img.shields.io/jetbrains/plugin/v/io.github.mobilebytelabs.kmpflavors.ide.svg)](https://plugins.jetbrains.com/plugin/io.github.mobilebytelabs.kmpflavors.ide)

---

## What it does (v0.1)

Three features designed to make matrix-mode KMP projects pleasant to navigate:

| Feature | What you see |
|---|---|
| **Project-view decoration** | Per-flavor source-set folders (`src/commonFree/`, `src/commonPaid/`, `src/commonStaging/`) get distinct icons + a grey `(kmpFlavors)` hint in the Project tool window — so they stand out from regular Kotlin source sets. |
| **Variant-switcher status-bar widget** | Status-bar widget at the bottom-right shows the currently-active variant (`Variant: freeDev`). Click it to open a popup listing every registered variant — pick one and it dispatches `./gradlew listActiveVariant -PkmpFlavor=<chosen>` to switch the active variant for subsequent compiles. |
| **Gradle-tool-window matrix-mode task grouping** | The 50+ matrix-mode tasks (`compileFreeDevKotlinDesktop`, `assembleAllDesktopVariants`, etc.) collapse under a single "kmpFlavors variants" group in the Gradle tool window. |

Plus a `Tools → Switch KMP Flavor Variant` action (Cmd+Shift+A discoverable) for keyboard-first users.

## Install

JetBrains Marketplace (recommended):

1. Open IntelliJ IDEA or Android Studio.
2. Settings → Plugins → Marketplace.
3. Search "KMP Product Flavors".
4. Install + restart.

Manual install from `.zip`:

1. Download the latest release from [Releases](https://github.com/MobileByteLabs/kmp-product-flavors-ide-plugin/releases).
2. Settings → Plugins → ⚙️ → Install Plugin from Disk.
3. Pick the downloaded `.zip`.

## Compatibility

| Plugin version | IDE versions | kmp-product-flavors Gradle plugin |
|---|---|---|
| 0.1.x | IntelliJ IDEA / Android Studio 2024.2+ (build 242+) | v2.2.0+ |

The plugin activates only on projects that apply `io.github.mobilebytelabs.kmpflavors` on at least one module — it's a no-op on other projects.

## How discovery works

v0.1 uses a pragmatic disk-scan heuristic:

- **Active variant**: reads `kmpFlavor` from `gradle.properties` (the runtime `-PkmpFlavor` override target); falls back to scanning convention plugins for `isDefault.set(true)`.
- **All variants**: regex-scans `KMPFlavorsConventionPlugin.kt` (or any `*.gradle.kts` containing `kmpFlavors { }`) for `flavors { register("...") }` + `buildTypes { register("...") }` and computes the cross-product.

This is intentionally simple. v0.2+ may upgrade to Gradle Tooling API for the same data.

## v0.1 limitations

- **Per-variant Compose hot-reload still active-only.** Switching variants via the widget needs a fresh `./gradlew composeApp:run` to take effect. v2.3 Phase 7 in the Gradle plugin will close this with true per-variant hot-reload.
- **Project-view decoration applies only at the canonical `src/<sourceSet>/` depth.** Nested generated paths or non-standard source layouts aren't decorated.
- **No variant-aware refactor.** Renaming a flavor doesn't auto-update per-flavor source-set references. Tracked for v0.2.

See the [v2.3 plan Phase 5](https://github.com/MobileByteLabs/kmp-product-flavors/tree/development/plan-layer/plans) for the v0.2 roadmap (rename refactor, per-variant gutter icons, breakpoint scoping).

## Development

```bash
./gradlew buildPlugin            # builds .zip at build/distributions/
./gradlew runIde                 # launches a sandboxed IDE with this plugin loaded
./gradlew verifyPlugin           # runs JetBrains Plugin Verifier against IDE versions
./gradlew publishPlugin          # publishes to Marketplace (requires INTELLIJ_PUBLISH_TOKEN)
```

`gradle.properties.pluginVersion` is the single version source of truth. The publish workflow auto-resolves the Marketplace channel from the version suffix: `-alpha.N` / `-beta.N` / `-rc.N` → `eap` channel; GA → `default`.

## License

Apache 2.0 — see [LICENSE](LICENSE).
