/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.statusbar

import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.impl.status.EditorBasedWidget
import com.intellij.ui.awt.RelativePoint
import com.intellij.util.Consumer
import io.github.mobilebytelabs.kmpflavors.ide.actions.VariantSwitchActionRouter
import io.github.mobilebytelabs.kmpflavors.ide.icons.KmpFlavorsIcons
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService
import java.awt.event.MouseEvent
import javax.swing.Icon

class VariantSwitcherWidget(project: Project) :
    EditorBasedWidget(project),
    StatusBarWidget.MultipleTextValuesPresentation,
    StatusBarWidget.IconPresentation {

    override fun ID(): String = VariantSwitcherWidgetFactory.WIDGET_ID

    override fun getPresentation(): StatusBarWidget.WidgetPresentation = this

    override fun getIcon(): Icon = KmpFlavorsIcons.VARIANT_SWITCHER

    /**
     * Status-bar text — shows the currently-resolved active variant.
     * Falls back to "kmpFlavors" when the service can't resolve.
     */
    override fun getSelectedValue(): String {
        val service = project.service<KmpFlavorsProjectService>()
        val active = service.resolveActiveVariant() ?: return "kmpFlavors"
        return "Variant: $active"
    }

    override fun getTooltipText(): String =
        "Click to switch the active kmp-product-flavors variant (-PkmpFlavor)"

    /**
     * Returns a popup that shows the variant-switcher menu when clicked.
     * IntelliJ uses the popup to render the variant list.
     */
    override fun getPopupStep(): com.intellij.openapi.ui.popup.ListPopup? {
        val service = project.service<KmpFlavorsProjectService>()
        val variants = service.resolveAllVariants()
        if (variants.isEmpty()) return null

        val group = DefaultActionGroup()
        val active = service.resolveActiveVariant()
        for (variant in variants) {
            val label = if (variant == active) "● $variant (active)" else variant
            group.add(object : AnAction(label) {
                override fun actionPerformed(e: AnActionEvent) {
                    VariantSwitchActionRouter.switchTo(project, variant)
                }
            })
        }
        return com.intellij.openapi.ui.popup.JBPopupFactory.getInstance().createActionGroupPopup(
            "Switch KMP Flavor Variant",
            group,
            com.intellij.openapi.actionSystem.impl.SimpleDataContext.getProjectContext(project),
            com.intellij.openapi.ui.popup.JBPopupFactory.ActionSelectionAid.SPEEDSEARCH,
            true,
        )
    }

    override fun getClickConsumer(): Consumer<MouseEvent>? = null
}
