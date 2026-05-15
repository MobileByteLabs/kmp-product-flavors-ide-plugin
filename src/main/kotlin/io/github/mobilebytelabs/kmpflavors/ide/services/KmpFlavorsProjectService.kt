/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.services

import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import java.io.File

/**
 * Per-project service that discovers kmp-product-flavors state from disk.
 *
 * Two interrogation surfaces:
 *   - [resolveActiveVariant] — reads `gradle.properties` for the `kmpFlavor`
 *     property override; falls back to the first flavor's `isDefault=true`
 *     by scanning per-module convention plugins; falls back to "main".
 *   - [resolveAllVariants] — best-effort scan of `kmpFlavors.flavors { }`
 *     blocks for declared flavor names, cross-producted with declared
 *     `buildTypes { }` names.
 *
 * v0.1 uses a pragmatic disk-scan heuristic (regex over `*.gradle.kts` +
 * `gradle.properties`). v0.2+ may upgrade to Gradle tooling API + bypass
 * the parse-the-DSL-by-regex approach.
 */
@Service(Service.Level.PROJECT)
class KmpFlavorsProjectService(private val project: Project) {

    private val log = thisLogger()

    /**
     * Returns the project-relative path of the active variant's source-set folder
     * (e.g., `commonFreeDev`), or null when the project doesn't apply
     * `io.github.mobilebytelabs.kmpflavors`.
     */
    fun resolveActiveVariant(): String? {
        val basePath = project.basePath ?: return null
        val gradleProps = File(basePath, "gradle.properties").takeIf { it.exists() } ?: return null
        val text = gradleProps.readText()
        // `-PkmpFlavor=...` is the runtime switch; gradle.properties holds the persisted default.
        val override = Regex("""^[ \t]*kmpFlavor[ \t]*=[ \t]*(\S+)""", RegexOption.MULTILINE)
            .find(text)?.groupValues?.get(1)
        if (override != null) {
            log.debug("Active variant resolved from gradle.properties.kmpFlavor: $override")
            return override
        }
        // Fall back to scanning convention plugins for `isDefault.set(true)`.
        val convention = findFile(File(basePath), "KMPFlavorsConventionPlugin.kt") ?: return null
        val defaultFlavor = Regex("""register\(\s*"(\w+)"\s*\)\s*\{[^}]*isDefault\.set\(true\)""", RegexOption.DOT_MATCHES_ALL)
            .find(convention.readText())?.groupValues?.get(1)
        return defaultFlavor?.also { log.debug("Active variant resolved from default flavor: $it") }
    }

    /**
     * Returns all variant names (flavor × buildType cross-product) discovered
     * in the project's convention plugin. Empty list when nothing's discoverable.
     */
    fun resolveAllVariants(): List<String> {
        val basePath = project.basePath ?: return emptyList()
        val convention = findFile(File(basePath), "KMPFlavorsConventionPlugin.kt") ?: return emptyList()
        val text = convention.readText()
        val flavors = Regex("""flavors\s*\{(.*?)\n\s*\}\s*\n""", RegexOption.DOT_MATCHES_ALL)
            .find(text)?.groupValues?.get(1)
            ?.let { Regex("""register\(\s*"(\w+)"\s*\)""").findAll(it).map { m -> m.groupValues[1] }.toList() }
            .orEmpty()
        val buildTypes = Regex("""buildTypes\s*\{(.*?)\n\s*\}\s*\n""", RegexOption.DOT_MATCHES_ALL)
            .find(text)?.groupValues?.get(1)
            ?.let { Regex("""register\(\s*"(\w+)"\s*\)""").findAll(it).map { m -> m.groupValues[1] }.toList() }
            .orEmpty()
        if (flavors.isEmpty()) return emptyList()
        if (buildTypes.isEmpty()) return flavors
        return flavors.flatMap { f -> buildTypes.map { bt -> "$f${bt.replaceFirstChar { it.uppercase() }}" } }
    }

    /**
     * Returns true when the project shows signs of applying kmp-product-flavors —
     * i.e., a `KMPFlavorsConventionPlugin.kt` file exists somewhere under basePath.
     * Used by extensions to short-circuit when the plugin isn't applied (avoid
     * spurious decoration on unrelated projects).
     */
    fun isKmpFlavorsApplied(): Boolean {
        val basePath = project.basePath ?: return false
        return findFile(File(basePath), "KMPFlavorsConventionPlugin.kt") != null ||
            findFile(File(basePath), "kmpFlavors {", checkInGradleFiles = true) != null
    }

    /**
     * Returns the set of per-flavor source-set directory names (e.g., commonFree,
     * commonPaid, commonStaging) that the plugin would have registered. Used by
     * the project-view decorator to know which folders to highlight.
     */
    fun flavorSourceSetNames(): Set<String> {
        val variants = resolveAllVariants()
        if (variants.isEmpty()) return emptySet()
        // common{Flavor} for each declared flavor + common{BuildType} for each declared build type.
        // We approximate by parsing flavor names from variant strings (split on uppercase boundary).
        val flavorNames = mutableSetOf<String>()
        for (variant in variants) {
            // Variant shape: "{flavor}{BuildType}" — split on first uppercase letter after position 0.
            val splitIdx = variant.indexOfFirst { it.isUpperCase() }.takeIf { it > 0 } ?: continue
            flavorNames += variant.substring(0, splitIdx)
            flavorNames += variant.substring(splitIdx).replaceFirstChar { it.lowercase() }
        }
        return flavorNames.map { "common${it.replaceFirstChar { ch -> ch.uppercase() }}" }.toSet()
    }

    private fun findFile(root: File, name: String, checkInGradleFiles: Boolean = false): File? {
        if (!root.exists()) return null
        return root.walkTopDown()
            .onEnter { it.name !in EXCLUDED_DIRS }
            .firstOrNull { f ->
                if (checkInGradleFiles && f.isFile && f.name.endsWith(".gradle.kts")) {
                    f.readText().contains(name)
                } else {
                    f.isFile && f.name == name
                }
            }
    }

    companion object {
        private val EXCLUDED_DIRS = setOf("build", ".gradle", ".idea", "node_modules", ".git", "out")
    }
}
