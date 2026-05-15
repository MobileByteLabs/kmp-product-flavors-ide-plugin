/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.services

import java.io.File

/**
 * Pure-Kotlin disk-scan discovery of kmp-product-flavors state. Extracted from
 * [KmpFlavorsProjectService] so it can be unit-tested against fixture directory
 * trees with no IntelliJ Platform harness.
 *
 * The service delegates every interrogation method here. Keep all IntelliJ-aware
 * concerns (Project, logger, services) in the service wrapper; keep all
 * disk-scan + regex logic here.
 */
internal object KmpFlavorsDiscovery {

    /**
     * Returns the active variant name for the project rooted at [basePath].
     *
     * Resolution order:
     *   1. `kmpFlavor=` property in `gradle.properties` (runtime `-PkmpFlavor`
     *      override target).
     *   2. First flavor declared `isDefault.set(true)` in any
     *      `KMPFlavorsConventionPlugin.kt` under [basePath].
     *   3. null when nothing is discoverable.
     */
    fun resolveActiveVariant(basePath: File): String? {
        if (!basePath.exists()) return null

        val gradleProps = File(basePath, "gradle.properties").takeIf { it.exists() }
        if (gradleProps != null) {
            val override = Regex(
                pattern = """^[ \t]*kmpFlavor[ \t]*=[ \t]*(\S+)""",
                option = RegexOption.MULTILINE,
            ).find(gradleProps.readText())?.groupValues?.get(1)
            if (override != null) return override
        }

        val convention = findFile(basePath, "KMPFlavorsConventionPlugin.kt") ?: return null
        return Regex(
            pattern = """register\(\s*"(\w+)"\s*\)\s*\{[^}]*isDefault\.set\(true\)""",
            option = RegexOption.DOT_MATCHES_ALL,
        ).find(convention.readText())?.groupValues?.get(1)
    }

    /**
     * Returns all variant names (flavor × buildType cross-product) discovered
     * in any convention plugin under [basePath]. Empty list when nothing is
     * discoverable.
     *
     * Variant shape: `{flavor}{BuildType}` (camelCase). Flavors only → flat
     * flavor list. BuildTypes only → empty list (no flavors to cross with).
     */
    fun resolveAllVariants(basePath: File): List<String> {
        if (!basePath.exists()) return emptyList()
        val convention = findFile(basePath, "KMPFlavorsConventionPlugin.kt") ?: return emptyList()
        val text = convention.readText()
        val flavors = parseRegisterBlock(text, "flavors")
        val buildTypes = parseRegisterBlock(text, "buildTypes")
        if (flavors.isEmpty()) return emptyList()
        if (buildTypes.isEmpty()) return flavors
        return flavors.flatMap { f ->
            buildTypes.map { bt -> "$f${bt.replaceFirstChar { it.uppercase() }}" }
        }
    }

    /**
     * Returns true when [basePath] contains a `KMPFlavorsConventionPlugin.kt`
     * file OR any `*.gradle.kts` file containing the literal string
     * `kmpFlavors {`. Used by IDE extensions to short-circuit decoration on
     * non-kmp-product-flavors projects.
     */
    fun isKmpFlavorsApplied(basePath: File): Boolean {
        if (!basePath.exists()) return false
        if (findFile(basePath, "KMPFlavorsConventionPlugin.kt") != null) return true
        return basePath.walkTopDown()
            .onEnter { it.name !in EXCLUDED_DIRS }
            .any { f ->
                f.isFile && f.name.endsWith(".gradle.kts") && f.readText().contains("kmpFlavors {")
            }
    }

    /**
     * Returns the set of per-flavor source-set directory names
     * (e.g. `commonFree`, `commonPaid`, `commonStaging`) that matrix mode
     * would have registered for the project rooted at [basePath]. Used by
     * the project-view decorator to know which folders to highlight.
     */
    fun flavorSourceSetNames(basePath: File): Set<String> {
        val variants = resolveAllVariants(basePath)
        if (variants.isEmpty()) return emptySet()
        // Split each "flavorBuildType" variant on the first uppercase boundary
        // after position 0; collect both halves as flavor / buildType bases.
        val flavorNames = mutableSetOf<String>()
        for (variant in variants) {
            val splitIdx = variant.indexOfFirst { it.isUpperCase() }.takeIf { it > 0 } ?: continue
            flavorNames += variant.substring(0, splitIdx)
            flavorNames += variant.substring(splitIdx).replaceFirstChar { it.lowercase() }
        }
        return flavorNames.map { "common${it.replaceFirstChar { ch -> ch.uppercase() }}" }.toSet()
    }

    /**
     * Helper — extract names declared via `register("name") { … }` inside a
     * named block (`flavors { … }` or `buildTypes { … }`) in the file's text.
     */
    private fun parseRegisterBlock(text: String, blockName: String): List<String> {
        val block = Regex(
            pattern = """${Regex.escape(blockName)}\s*\{(.*?)\n\s*\}\s*\n""",
            option = RegexOption.DOT_MATCHES_ALL,
        ).find(text)?.groupValues?.get(1) ?: return emptyList()
        return Regex("""register\(\s*"(\w+)"\s*\)""")
            .findAll(block).map { it.groupValues[1] }.toList()
    }

    private fun findFile(root: File, name: String): File? =
        root.walkTopDown()
            .onEnter { it.name !in EXCLUDED_DIRS }
            .firstOrNull { it.isFile && it.name == name }

    private val EXCLUDED_DIRS: Set<String> = setOf(
        "build", ".gradle", ".idea", "node_modules", ".git", "out",
    )
}

/**
 * Single-argument [Regex] constructor that wraps the trailing `option:` syntax
 * the discovery code uses for readability. Identical semantics to
 * `Regex(pattern, setOf(option))`.
 */
private fun Regex(pattern: String, option: RegexOption): Regex = Regex(pattern, setOf(option))
