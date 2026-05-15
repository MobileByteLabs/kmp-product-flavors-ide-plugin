/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.components.service
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.ListPopup
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService

/**
 * v2.3 Phase 5A.2 — Tools menu entry point for variant switching.
 *
 * Equivalent to clicking the status-bar widget; provided so keyboard-driven
 * users (Cmd+Shift+A → "Switch KMP Flavor Variant") + Tools menu users
 * have a non-mouse path.
 */
class SwitchVariantAction : AnAction() {

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val service = project.service<KmpFlavorsProjectService>()
        val variants = service.resolveAllVariants()
        if (variants.isEmpty()) return

        val active = service.resolveActiveVariant()
        val popup: ListPopup = JBPopupFactory.getInstance().createListPopup(
            object : BaseListPopupStep<String>("Switch KMP Flavor Variant", variants) {
                override fun getTextFor(value: String): String =
                    if (value == active) "● $value (active)" else value

                override fun onChosen(selectedValue: String, finalChoice: Boolean): PopupStep<*>? {
                    if (finalChoice && selectedValue != active) {
                        VariantSwitchActionRouter.switchTo(project, selectedValue)
                    }
                    return FINAL_CHOICE
                }
            }
        )
        popup.showCenteredInCurrentWindow(project)
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        val enabled = project != null &&
            project.service<KmpFlavorsProjectService>().isKmpFlavorsApplied()
        e.presentation.isEnabledAndVisible = enabled
    }
}
