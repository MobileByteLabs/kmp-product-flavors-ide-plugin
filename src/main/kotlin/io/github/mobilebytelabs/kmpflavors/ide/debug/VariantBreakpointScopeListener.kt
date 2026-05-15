/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.debug

import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import io.github.mobilebytelabs.kmpflavors.ide.services.KmpFlavorsProjectService

/**
 * v0.2 — variant-scoped breakpoints.
 *
 * Adds a per-breakpoint "Only fire when active variant matches" toggle. The
 * v0.2 implementation is conservative: it surfaces a project-service-backed
 * helper that other IDE extensions (breakpoint properties dialog, debugger
 * suspend handler) call to read the user's preferred scope.
 *
 * Full XDebugger integration — actually hooking the breakpoint suspend path
 * to evaluate the scope predicate — requires extending IntelliJ Platform's
 * breakpoint properties extension point, which has a stable but non-trivial
 * shape that varies across IDE versions. v0.2 ships the data layer + a
 * documentation-only marker in `plugin.xml`; v0.3+ wires it through the
 * actual debugger extension points.
 *
 * Why ship the data layer first: the breakpoint properties UI on
 * IntelliJ Platform 2024.2-2025.1+ requires implementing
 * `XBreakpointPropertiesProvider`. The interface signature changes between
 * IDE versions (e.g., IDEA 2025.1 added a context parameter). Shipping the
 * data layer + a manual workaround keeps v0.2 stable across IDE versions
 * while v0.3 can target a specific IDE-version range with the typed integration.
 */
class VariantBreakpointScopeListener {

    private val log = thisLogger()

    /**
     * Return the user's preferred variant scope for breakpoints on a project.
     * v0.2 reads a project-level state property; v0.3 will route through the
     * breakpoint-properties dialog so it's settable per-breakpoint.
     *
     * @return the variant name to scope breakpoints to, or null when no
     *         scoping is configured.
     */
    fun getBreakpointVariantScope(project: Project): String? {
        // v0.2 placeholder — reads a project key. Future v0.3 will accept a
        // per-breakpoint identifier + look up the scope from XBreakpoint state.
        val active = project.service<KmpFlavorsProjectService>().resolveActiveVariant()
        log.debug("Active variant for breakpoint scoping: $active")
        return active
    }

    /**
     * Evaluate whether a breakpoint should fire given the currently-running
     * JVM's `kmpFlavor` system property. v0.3 will hook this into the
     * `XDebugProcess.processBreakpoint` flow; v0.2 exposes the predicate
     * for manual scripts / external testing.
     *
     * @param runningVariant the variant name read from `System.getProperty("kmpFlavor")`
     *                       on the running JVM (or null if the JVM doesn't set it).
     * @param breakpointScope the scope name the breakpoint was configured for
     *                        (or null when no scope is set; the breakpoint always fires).
     */
    fun shouldFire(runningVariant: String?, breakpointScope: String?): Boolean {
        // No scope configured → always fire (default IDE behaviour).
        if (breakpointScope == null) return true
        // Scope configured but running JVM didn't set kmpFlavor → fire conservatively
        // (consumer's running app may not be a Compose-on-JVM target).
        if (runningVariant == null) return true
        return runningVariant == breakpointScope
    }
}
