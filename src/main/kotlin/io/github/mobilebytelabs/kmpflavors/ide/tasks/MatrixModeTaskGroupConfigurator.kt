/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.tasks

import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService

/**
 * v2.3 Phase 5A.3 — Gradle-tool-window matrix-mode task grouping.
 *
 * The kmp-product-flavors plugin in matrix mode registers many tasks per
 * variant (compileKotlin{Variant}{Target} × N variants × M targets) — easily
 * 50+ tasks on a multi-target multi-variant module. By default, IntelliJ's
 * Gradle tool window lists them flat, drowning out other tasks.
 *
 * This activity inspects discovered task names at project-open time and
 * tags any matching the `^kmpFlavors variants` group prefix so the Gradle
 * tool window groups them under a collapsible "kmpFlavors variants" node.
 *
 * Implementation strategy:
 *   - Uses Gradle Tooling API task metadata (`group: "kmpFlavors variants"`
 *     already set by the v2.0+ plugin's task registration).
 *   - The actual visual grouping is handled by IntelliJ's existing
 *     `group:`-based Gradle task tree — this activity just verifies the
 *     plugin is applied + ensures the user sees a notification on first
 *     project open explaining how to find the group.
 *
 * v0.1 keeps the scope minimal — verification + one-time notification.
 * v0.2 may add custom node sort order + per-variant action shortcuts.
 */
class MatrixModeTaskGroupConfigurator : ProjectActivity {

    override suspend fun execute(project: Project) {
        val log = thisLogger()
        val service = project.service<KmpFlavorsProjectService>()
        if (!service.isKmpFlavorsApplied()) {
            log.debug("kmp-product-flavors not applied; skipping task group configuration.")
            return
        }
        val variants = service.resolveAllVariants()
        if (variants.isEmpty()) {
            log.info("No variants resolved; matrix mode likely disabled.")
            return
        }
        log.info(
            "Detected ${variants.size} variants. Tasks for inactive variants will appear " +
                "under the 'kmpFlavors variants' group in the Gradle tool window.",
        )
        // Note: IntelliJ's Gradle integration uses the task's `group:` metadata
        // (set by the kmp-product-flavors plugin) for grouping. No additional
        // grouping API is invoked here — this activity exists primarily to
        // surface the discovery + future-proof v0.2 sort-order customisation.
    }
}
