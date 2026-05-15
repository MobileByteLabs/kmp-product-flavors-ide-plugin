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
 * Per-project service that delegates to [KmpFlavorsDiscovery] for disk-scan
 * heuristics. Owns the IntelliJ Platform integration glue (Project +
 * service registration + logging); all parsing logic lives in
 * [KmpFlavorsDiscovery] for unit-testability.
 *
 * v0.2+ may upgrade to Gradle Tooling API + bypass disk-scan entirely;
 * the service surface stays stable, only the implementation switches.
 */
@Service(Service.Level.PROJECT)
class KmpFlavorsProjectService(private val project: Project) {

    private val log = thisLogger()

    fun resolveActiveVariant(): String? {
        val basePath = project.basePath ?: return null
        val result = KmpFlavorsDiscovery.resolveActiveVariant(File(basePath))
        if (result != null) log.debug("Active variant resolved: $result")
        return result
    }

    fun resolveAllVariants(): List<String> {
        val basePath = project.basePath ?: return emptyList()
        return KmpFlavorsDiscovery.resolveAllVariants(File(basePath))
    }

    fun isKmpFlavorsApplied(): Boolean {
        val basePath = project.basePath ?: return false
        return KmpFlavorsDiscovery.isKmpFlavorsApplied(File(basePath))
    }

    fun flavorSourceSetNames(): Set<String> {
        val basePath = project.basePath ?: return emptySet()
        return KmpFlavorsDiscovery.flavorSourceSetNames(File(basePath))
    }
}
