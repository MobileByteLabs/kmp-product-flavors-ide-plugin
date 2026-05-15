/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.icons

import com.intellij.openapi.util.IconLoader

/**
 * Central icon registry. SVGs ship under `src/main/resources/icons/`.
 * v0.1 reuses a single icon for all decoration; v0.2 may differentiate
 * per-flavor (free, paid, enterprise, etc.) with separate SVGs.
 */
object KmpFlavorsIcons {
    @JvmField
    val FLAVOR_SOURCE_SET = IconLoader.getIcon("/icons/flavor.svg", KmpFlavorsIcons::class.java)

    @JvmField
    val VARIANT_SWITCHER = IconLoader.getIcon("/icons/variant.svg", KmpFlavorsIcons::class.java)
}
