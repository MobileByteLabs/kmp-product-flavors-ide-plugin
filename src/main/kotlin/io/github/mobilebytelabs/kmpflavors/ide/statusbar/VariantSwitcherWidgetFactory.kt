/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.statusbar

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService

/**
 * v2.3 Phase 5A.2 — variant-switcher status-bar widget factory.
 *
 * The widget renders in the IDE status bar (bottom-right) and only shows
 * when the project applies `io.github.mobilebytelabs.kmpflavors`. Clicking
 * the widget opens a popup with all registered variants; selecting one
 * dispatches a Gradle run with `-PkmpFlavor=<selected>` so the new active
 * variant takes effect on the next compileKotlin* + composeApp:run.
 *
 * Pairs with v2.2 Phase 2A Option B (`./gradlew listActiveVariant`) — the
 * CLI helper + this widget together give a workable per-variant UX
 * pending Phase 7 (true per-variant Compose hot-reload).
 */
class VariantSwitcherWidgetFactory : StatusBarWidgetFactory {

    override fun getId(): String = WIDGET_ID

    override fun getDisplayName(): String = "KMP Flavor Variant Switcher"

    override fun isAvailable(project: Project): Boolean =
        project.service<KmpFlavorsProjectService>().isKmpFlavorsApplied()

    override fun createWidget(project: Project): StatusBarWidget = VariantSwitcherWidget(project)

    override fun disposeWidget(widget: StatusBarWidget) {
        widget.dispose()
    }

    override fun canBeEnabledOn(statusBar: com.intellij.openapi.wm.StatusBar): Boolean = true

    companion object {
        const val WIDGET_ID = "kmpflavors.variantSwitcher"
    }
}
