/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.projectview

import com.intellij.ide.projectView.PresentationData
import com.intellij.ide.projectView.ProjectViewNode
import com.intellij.ide.projectView.ProjectViewNodeDecorator
import com.intellij.openapi.components.service
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.SimpleTextAttributes
import io.github.mobilebytelabs.kmpflavors.ide.icons.KmpFlavorsIcons
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService

/**
 * v2.3 Phase 5A.1 — project-view decoration.
 *
 * Decorates per-flavor source-set folders (`src/commonFree/`, `src/commonPaid/`,
 * `src/commonStaging/`, etc.) so they stand out from other Kotlin source sets
 * in the Project tool window. The plugin's matrix-mode auto-registers many
 * such folders + without decoration they're indistinguishable from regular
 * Kotlin source sets.
 *
 * Decoration applied:
 *   - Custom kmpFlavors icon (overrides the default folder icon).
 *   - Grey location hint suffix " (kmpFlavors)" to make the source set's
 *     origin clickable / explorable.
 *
 * No-op when:
 *   - Project doesn't apply kmp-product-flavors (no convention plugin file found).
 *   - Folder name doesn't match a declared flavor / build type source set.
 *
 * Safe across module reloads — the decorator re-runs on every project view
 * refresh + uses [KmpFlavorsProjectService] for memoised state.
 */
class FlavorSourceSetNodeDecorator : ProjectViewNodeDecorator {

    override fun decorate(node: ProjectViewNode<*>, data: PresentationData) {
        val project = node.project ?: return
        val service = project.service<KmpFlavorsProjectService>()
        if (!service.isKmpFlavorsApplied()) return

        val virtualFile = node.virtualFile ?: return
        if (!virtualFile.isDirectory) return
        if (!isUnderSrcRoot(virtualFile)) return

        val flavorNames = service.flavorSourceSetNames()
        if (virtualFile.name !in flavorNames) return

        data.setIcon(KmpFlavorsIcons.FLAVOR_SOURCE_SET)
        data.addText(virtualFile.name, SimpleTextAttributes.REGULAR_ATTRIBUTES)
        data.addText(" (kmpFlavors)", SimpleTextAttributes.GRAYED_ATTRIBUTES)
    }

    /**
     * True when the folder is at the canonical `src/<sourceSetName>/` depth.
     * Avoids false positives on `build/commonFree/` or generated paths.
     */
    private fun isUnderSrcRoot(file: VirtualFile): Boolean {
        val parent = file.parent ?: return false
        return parent.name == "src"
    }
}
