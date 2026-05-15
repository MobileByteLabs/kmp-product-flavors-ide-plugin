/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.markers

import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.LineMarkerProvider
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import io.github.mobilebytelabs.kmpflavors.ide.icons.KmpFlavorsIcons
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService
import org.jetbrains.kotlin.psi.KtFile

/**
 * v0.2 — per-variant gutter icons.
 *
 * Renders a left-margin gutter icon next to the package declaration of every
 * Kotlin source file located under a per-flavor source set directory
 * (e.g., `src/commonFree/kotlin/...`, `src/commonPaid/kotlin/...`).
 *
 * Icon resolution:
 *   - Reuses the v0.1 [KmpFlavorsIcons.FLAVOR_SOURCE_SET] icon for every flavor
 *     in v0.2. Future v0.3+ may differentiate per-flavor (one icon per
 *     declared flavor name) once consumer feedback informs the design.
 *
 * The marker fires only on the file-level PSI element (typically the package
 * statement). Per-line gutter spam would be noise; a single per-file marker
 * is enough to convey "this file lives in flavor X".
 */
class VariantGutterIconProvider : LineMarkerProvider {

    override fun getLineMarkerInfo(element: PsiElement): LineMarkerInfo<*>? {
        // Only mark Kotlin files; ignore Java + other types.
        if (element !is KtFile) return null
        val virtualFile = element.virtualFile ?: return null
        val project = element.project

        // Cheap early-exit when the project doesn't apply kmp-product-flavors.
        val service = project.service<KmpFlavorsProjectService>()
        if (!service.isKmpFlavorsApplied()) return null

        // Resolve the file's source-set membership. We look up the directory
        // chain for a name matching the discovered per-flavor source-set names.
        val sourceSetName = resolveSourceSetName(virtualFile, service) ?: return null

        // Marker target = the file's package directive PSI element. If no package
        // is declared, fall back to the first child PSI of the KtFile.
        val target: PsiElement = element.packageDirective ?: element.firstChild ?: return null

        return LineMarkerInfo(
            target,
            target.textRange,
            KmpFlavorsIcons.FLAVOR_SOURCE_SET,
            { "kmpFlavors source set: $sourceSetName" },
            null,
            GutterIconRenderer.Alignment.LEFT,
            { "kmpFlavors source set: $sourceSetName" },
        )
    }

    /**
     * Walk the file's ancestor directory chain looking for a directory whose name
     * matches a discovered per-flavor source-set name (e.g., `commonFree`,
     * `commonPaid`, `commonStaging`). Returns the matched source-set name or null.
     *
     * Limited to 6 levels up the tree — anything deeper than `project/src/commonX/kotlin/.../File.kt`
     * is unlikely and walking the entire project root for every Kotlin file is wasteful.
     */
    private fun resolveSourceSetName(
        file: com.intellij.openapi.vfs.VirtualFile,
        service: KmpFlavorsProjectService,
    ): String? {
        val flavorSourceSets = service.flavorSourceSetNames()
        if (flavorSourceSets.isEmpty()) return null

        var current = file.parent
        var depth = 0
        while (current != null && depth < 6) {
            if (current.name in flavorSourceSets) return current.name
            current = current.parent
            depth += 1
        }
        return null
    }
}
