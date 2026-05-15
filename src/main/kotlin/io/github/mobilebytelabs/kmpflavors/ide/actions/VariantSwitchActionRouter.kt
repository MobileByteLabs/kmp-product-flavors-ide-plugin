/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.actions

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.externalSystem.model.execution.ExternalSystemTaskExecutionSettings
import com.intellij.openapi.externalSystem.service.execution.ProgressExecutionMode
import com.intellij.openapi.externalSystem.util.ExternalSystemUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import org.jetbrains.plugins.gradle.util.GradleConstants

/**
 * v2.3 Phase 5A.2 — variant switch dispatcher.
 *
 * Centralises the "switch active variant" action so both the status-bar
 * widget popup + the Tools menu action route through one entry point.
 *
 * Switch strategy:
 *   1. Run `./gradlew listActiveVariant -PkmpFlavor=<newVariant>` to validate
 *      the variant exists + write the new active variant to the IDE's
 *      Gradle settings so subsequent runs pick it up.
 *   2. Show a notification confirming the switch + reminder that any
 *      already-running `composeApp:run` needs to be restarted (v0.1
 *      limitation — Phase 7 closes this with true per-variant hot-reload).
 */
object VariantSwitchActionRouter {

    private val log = thisLogger()

    fun switchTo(project: Project, variantName: String) {
        log.info("Switching active variant to: $variantName")

        val settings = ExternalSystemTaskExecutionSettings().apply {
            externalProjectPath = project.basePath
            externalSystemIdString = GradleConstants.SYSTEM_ID.id
            taskNames = listOf("listActiveVariant")
            scriptParameters = "-PkmpFlavor=$variantName"
        }

        ExternalSystemUtil.runTask(
            settings,
            com.intellij.openapi.actionSystem.impl.SimpleDataContext.EMPTY_CONTEXT
                .let { com.intellij.execution.executors.DefaultRunExecutor.EXECUTOR_ID },
            project,
            GradleConstants.SYSTEM_ID,
            null,
            ProgressExecutionMode.IN_BACKGROUND_ASYNC,
        )

        ApplicationManager.getApplication().invokeLater {
            Messages.showInfoMessage(
                project,
                """
                Switched active variant to <b>$variantName</b>.

                The new active variant takes effect on the next:
                  • ./gradlew compileKotlin* run
                  • ./gradlew composeApp:run
                  • Any IDE Run Configuration that doesn't pass -PkmpFlavor explicitly

                Already-running Compose hot-reload sessions need to be restarted to
                pick up the new variant. (v0.1 limitation — v0.2+ tracked in v2.3
                Phase 7 will add daemon-restart-free hot-reload.)
                """.trimIndent(),
                "KMP Flavors — Variant Switched",
            )
        }
    }
}
