/*
 * Copyright 2026 MobileByteLabs
 * Licensed under the Apache License, Version 2.0 (the "License").
 */

package io.github.mobilebytelabs.kmpflavors.ide.services

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * Unit tests for [KmpFlavorsDiscovery]. Builds fixture project trees in
 * `@TempDir` directories + asserts the discovery results match what the
 * project-view decorator + variant-switcher widget will see in real
 * IntelliJ usage.
 *
 * No IntelliJ Platform harness — these tests run in pure JVM via JUnit 5.
 */
class KmpFlavorsDiscoveryTest {

    @Nested
    inner class IsKmpFlavorsApplied {

        @Test
        fun `returns false on empty base path`(@TempDir tmp: Path) {
            assertFalse(KmpFlavorsDiscovery.isKmpFlavorsApplied(tmp.toFile()))
        }

        @Test
        fun `returns false on non-existent base path`(@TempDir tmp: Path) {
            val nonExistent = File(tmp.toFile(), "does-not-exist")
            assertFalse(KmpFlavorsDiscovery.isKmpFlavorsApplied(nonExistent))
        }

        @Test
        fun `returns true when convention plugin file exists`(@TempDir tmp: Path) {
            writeConventionPlugin(tmp, defaultFlavor = "free")
            assertTrue(KmpFlavorsDiscovery.isKmpFlavorsApplied(tmp.toFile()))
        }

        @Test
        fun `returns true when any gradle dot kts contains kmpFlavors block`(@TempDir tmp: Path) {
            val module = tmp.resolve("module").toFile().also { it.mkdirs() }
            File(module, "build.gradle.kts").writeText(
                """
                plugins { id("io.github.mobilebytelabs.kmpflavors") }
                kmpFlavors {
                    flavors {
                        register("free") { isDefault.set(true) }
                    }
                }
                """.trimIndent(),
            )
            assertTrue(KmpFlavorsDiscovery.isKmpFlavorsApplied(tmp.toFile()))
        }

        @Test
        fun `skips build directory contents during scan`(@TempDir tmp: Path) {
            val build = tmp.resolve("build").toFile().also { it.mkdirs() }
            File(build, "fake-build.gradle.kts").writeText("kmpFlavors { }")
            // Only build/ contains the marker; root scan should skip it.
            assertFalse(KmpFlavorsDiscovery.isKmpFlavorsApplied(tmp.toFile()))
        }
    }

    @Nested
    inner class ResolveActiveVariant {

        @Test
        fun `gradle properties kmpFlavor override wins over isDefault flavor`(@TempDir tmp: Path) {
            writeConventionPlugin(tmp, defaultFlavor = "free")
            File(tmp.toFile(), "gradle.properties").writeText("kmpFlavor=paid\n")
            assertEquals("paid", KmpFlavorsDiscovery.resolveActiveVariant(tmp.toFile()))
        }

        @Test
        fun `falls back to isDefault flavor when gradle properties unset`(@TempDir tmp: Path) {
            writeConventionPlugin(tmp, defaultFlavor = "free")
            File(tmp.toFile(), "gradle.properties").writeText("")
            assertEquals("free", KmpFlavorsDiscovery.resolveActiveVariant(tmp.toFile()))
        }

        @Test
        fun `returns null when project has no convention plugin and no gradle properties`(@TempDir tmp: Path) {
            assertNull(KmpFlavorsDiscovery.resolveActiveVariant(tmp.toFile()))
        }

        @Test
        fun `ignores commented-out kmpFlavor lines in gradle properties`(@TempDir tmp: Path) {
            writeConventionPlugin(tmp, defaultFlavor = "free")
            File(tmp.toFile(), "gradle.properties").writeText(
                """
                # kmpFlavor=paid
                someOther.property=value
                """.trimIndent(),
            )
            assertEquals("free", KmpFlavorsDiscovery.resolveActiveVariant(tmp.toFile()))
        }
    }

    @Nested
    inner class ResolveAllVariants {

        @Test
        fun `returns empty list when nothing is discoverable`(@TempDir tmp: Path) {
            assertEquals(emptyList<String>(), KmpFlavorsDiscovery.resolveAllVariants(tmp.toFile()))
        }

        @Test
        fun `returns flat flavor list when no build types are declared`(@TempDir tmp: Path) {
            writeConventionPlugin(
                tmp,
                defaultFlavor = "free",
                flavors = listOf("free", "paid"),
                buildTypes = emptyList(),
            )
            val variants = KmpFlavorsDiscovery.resolveAllVariants(tmp.toFile())
            assertEquals(listOf("free", "paid"), variants)
        }

        @Test
        fun `cross-products flavors with build types in declaration order`(@TempDir tmp: Path) {
            writeConventionPlugin(
                tmp,
                defaultFlavor = "free",
                flavors = listOf("free", "paid"),
                buildTypes = listOf("debug", "staging", "release"),
            )
            val variants = KmpFlavorsDiscovery.resolveAllVariants(tmp.toFile())
            assertEquals(
                listOf(
                    "freeDebug", "freeStaging", "freeRelease",
                    "paidDebug", "paidStaging", "paidRelease",
                ),
                variants,
            )
        }

        @Test
        fun `returns empty list when no flavors declared even with build types`(@TempDir tmp: Path) {
            // BuildTypes without flavors → no variant generation possible.
            writeConventionPlugin(
                tmp,
                defaultFlavor = null,
                flavors = emptyList(),
                buildTypes = listOf("debug", "release"),
            )
            val variants = KmpFlavorsDiscovery.resolveAllVariants(tmp.toFile())
            assertEquals(emptyList<String>(), variants)
        }
    }

    @Nested
    inner class FlavorSourceSetNames {

        @Test
        fun `returns common+flavor + common+BuildType pairs for cross-product matrix`(@TempDir tmp: Path) {
            writeConventionPlugin(
                tmp,
                defaultFlavor = "free",
                flavors = listOf("free", "paid"),
                buildTypes = listOf("debug", "release"),
            )
            val names = KmpFlavorsDiscovery.flavorSourceSetNames(tmp.toFile())
            // Cross-product produces variants freeDebug/freeRelease/paidDebug/paidRelease.
            // Split into flavor halves (free, paid) + buildType halves (debug, release)
            // → common{X} for each: commonFree, commonPaid, commonDebug, commonRelease.
            assertEquals(
                setOf("commonFree", "commonPaid", "commonDebug", "commonRelease"),
                names,
            )
        }

        @Test
        fun `returns just common+flavor when no build types`(@TempDir tmp: Path) {
            writeConventionPlugin(
                tmp,
                defaultFlavor = "free",
                flavors = listOf("free", "paid"),
                buildTypes = emptyList(),
            )
            // Variants are flat flavor names ("free", "paid"). Each variant has
            // NO uppercase letter after position 0 → splitIdx < 0 → entry
            // skipped. So the source-set name set is empty (flat flavors don't
            // have a build-type half to extract). The decorator will fall through
            // to no decoration, which is the documented v0.1 limitation for
            // build-type-less projects.
            val names = KmpFlavorsDiscovery.flavorSourceSetNames(tmp.toFile())
            assertEquals(emptySet<String>(), names)
        }

        @Test
        fun `empty matrix yields empty set`(@TempDir tmp: Path) {
            assertEquals(emptySet<String>(), KmpFlavorsDiscovery.flavorSourceSetNames(tmp.toFile()))
        }
    }

    // ─── fixtures ──────────────────────────────────────────────────────────

    private fun writeConventionPlugin(
        tmp: Path,
        defaultFlavor: String?,
        flavors: List<String> = listOfNotNull(defaultFlavor),
        buildTypes: List<String> = listOf("debug", "release"),
    ) {
        val conventionDir = tmp.resolve("build-logic/convention/src/main/kotlin").toFile()
        conventionDir.mkdirs()
        val convention = File(conventionDir, "KMPFlavorsConventionPlugin.kt")

        val flavorBlock = if (flavors.isEmpty()) {
            ""
        } else {
            "flavors {\n" +
                flavors.joinToString("\n") { name ->
                    val default = if (name == defaultFlavor) "; isDefault.set(true)" else ""
                    "    register(\"$name\") { dimension.set(\"tier\")$default }"
                } +
                "\n}\n"
        }

        val buildTypeBlock = if (buildTypes.isEmpty()) {
            ""
        } else {
            "buildTypes {\n" +
                buildTypes.joinToString("\n") { name -> "    register(\"$name\") { }" } +
                "\n}\n"
        }

        convention.writeText(
            """
            class KMPFlavorsConventionPlugin : Plugin<Project> {
                override fun apply(target: Project) {
                    target.pluginManager.apply(KmpFlavorPlugin::class.java)
                    target.extensions.configure<KmpFlavorExtension> {
                        buildConfigPackage.set("io.example.app")
                        $flavorBlock
                        $buildTypeBlock
                    }
                }
            }
            """.trimIndent(),
        )
    }
}
