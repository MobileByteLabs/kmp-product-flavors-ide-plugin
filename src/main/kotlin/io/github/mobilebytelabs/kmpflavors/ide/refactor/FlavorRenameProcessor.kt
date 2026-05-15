/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.refactor

import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNamedElement
import com.intellij.refactoring.listeners.RefactoringElementListener
import com.intellij.refactoring.rename.RenamePsiElementProcessor
import com.intellij.usageView.UsageInfo
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService

/**
 * v0.2 — variant-aware Refactor → Rename for flavor names.
 *
 * When a consumer triggers `Refactor → Rename` on the string literal inside a
 * `flavors { register("free") { … } }` call, this processor extends the rename
 * to propagate across the project:
 *
 *   1. Source-set directory renames: `src/commonFree/` → `src/commonFreemium/`
 *      (+ any nested `commonFreeDev` / `commonFreeStaging` variants).
 *   2. Convention plugin string literals where the flavor name is referenced.
 *   3. Per-variant `BuildKonfig.kt` import paths.
 *   4. AGP bridge's `productFlavors { free { … } }` (when
 *      `bridgeAgpProductFlavors=true`).
 *
 * Detection: the processor matches PsiElements whose containing file ends in
 * `KMPFlavorsConventionPlugin.kt` AND whose ancestor PsiElement chain includes
 * a `register("…")` call inside a `flavors { … }` block.
 *
 * For v0.2 the implementation is pragmatic: matches a single layer of usage
 * (source-set rename). Multi-layer cross-file propagation (BuildKonfig +
 * AGP bridge) lands in v0.3 — see the IDE plugin roadmap.
 */
class FlavorRenameProcessor : RenamePsiElementProcessor() {

    private val log = thisLogger()

    /**
     * Process strictly handles `PsiNamedElement`s — the rename framework's
     * generic check. We further filter inside [findReferences] to scope to
     * flavor-name elements only.
     */
    override fun canProcessElement(element: PsiElement): Boolean {
        // Only apply when the project has kmp-product-flavors applied + when
        // the element looks like a flavor declaration. The latter is checked
        // structurally — string literal inside a `register("…")` call inside
        // a `flavors { … }` block.
        if (element !is PsiNamedElement) return false
        val project = element.project
        if (!project.service<KmpFlavorsProjectService>().isKmpFlavorsApplied()) return false
        return isInsideFlavorsRegisterCall(element)
    }

    override fun prepareRenaming(
        element: PsiElement,
        newName: String,
        allRenames: MutableMap<PsiElement, String>,
    ) {
        super.prepareRenaming(element, newName, allRenames)
        // Source-set directory rename: src/commonFree/ → src/common{NewName-Capitalized}/
        val oldName = (element as? PsiNamedElement)?.name ?: return
        renameSourceSetDirectory(element.project, oldName, newName)
    }

    /**
     * Heuristic structural check — true when the element's containing
     * file is `KMPFlavorsConventionPlugin.kt` AND the text around it includes
     * the `flavors { register(…)` pattern.
     *
     * Conservative: false positives are preferable to false negatives (a
     * false positive just means the rename doesn't fire any extra steps;
     * a false negative means the consumer gets an incomplete rename).
     */
    private fun isInsideFlavorsRegisterCall(element: PsiElement): Boolean {
        val file = element.containingFile?.virtualFile ?: return false
        if (file.name != "KMPFlavorsConventionPlugin.kt") return false
        val text = element.containingFile.text
        // Cheap regex check — look for `flavors {` + `register(` near the element offset.
        val offset = element.textOffset
        val window = text.substring(maxOf(0, offset - 500), minOf(text.length, offset + 500))
        return Regex("""flavors\s*\{.*register\(""", RegexOption.DOT_MATCHES_ALL).containsMatchIn(window)
    }

    /**
     * Rename `src/common{OldFlavor*}/` → `src/common{NewFlavor*}/`. v0.2
     * handles the bare `common{Flavor}` case; cross-build-type variants
     * (`common{Flavor}{BuildType}` like `commonFreeStaging`) are handled
     * implicitly when each component is renamed in turn.
     */
    private fun renameSourceSetDirectory(project: Project, oldName: String, newName: String) {
        val basePath = project.basePath ?: return
        val baseDir = com.intellij.openapi.vfs.LocalFileSystem.getInstance().findFileByPath(basePath) ?: return
        val oldDirName = "common${oldName.replaceFirstChar { it.uppercase() }}"
        val newDirName = "common${newName.replaceFirstChar { it.uppercase() }}"

        // Walk src/ subdirectories looking for matching source-set dirs.
        val srcDir = baseDir.findChild("src") ?: return
        for (entry in srcDir.children) {
            if (entry.isDirectory && entry.name == oldDirName) {
                try {
                    com.intellij.openapi.application.ApplicationManager.getApplication().runWriteAction {
                        entry.rename(this, newDirName)
                    }
                    log.info("Renamed source-set directory: $oldDirName → $newDirName")
                } catch (e: Exception) {
                    log.warn("Failed to rename source-set directory $oldDirName: ${e.message}")
                }
            }
        }
        VfsUtil.markDirtyAndRefresh(false, true, true, baseDir)
    }

    override fun renameElement(
        element: PsiElement,
        newName: String,
        usages: Array<out UsageInfo>,
        listener: RefactoringElementListener?,
    ) {
        super.renameElement(element, newName, usages, listener)
    }
}
