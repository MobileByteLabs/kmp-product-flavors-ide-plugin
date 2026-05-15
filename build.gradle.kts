import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.intellij.platform") version "2.2.1"
}

group = "io.github.mobilebytelabs.kmpflavors.ide"
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    jvmToolchain(17)
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        val platformType = providers.gradleProperty("intellijPlatformType").get()
        val platformVersion = providers.gradleProperty("intellijPlatformVersion").get()
        create(IntelliJPlatformType.fromCode(platformType), platformVersion)

        bundledPlugin("com.intellij.gradle")
        bundledPlugin("org.jetbrains.kotlin")

        pluginVerifier()
        zipSigner()
        instrumentationTools()
    }

    // v0.1 unit tests — pure JUnit, no IntelliJ harness required for the
    // disk-scan heuristic tests in KmpFlavorsProjectServiceTest. The
    // IntelliJ Platform plugin test framework (BasePlatformTestCase)
    // is added later for component-integration tests (v0.2+).
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testImplementation("org.junit.jupiter:junit-jupiter-params:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
}

intellijPlatform {
    pluginConfiguration {
        id = "io.github.mobilebytelabs.kmpflavors.ide"
        name = "KMP Product Flavors"
        version = providers.gradleProperty("pluginVersion").get()

        description.set(
            """
            <h3>KMP Product Flavors — IDE companion plugin</h3>
            <p>
                IDE companion for the <a href="https://github.com/MobileByteLabs/kmp-product-flavors">kmp-product-flavors</a>
                Kotlin Multiplatform Gradle plugin. v0.1 features:
            </p>
            <ul>
                <li><b>Project-view decoration</b> — per-flavor source-set folders (<code>src/commonFree/</code>,
                <code>src/commonPaid/</code>, ...) get distinct icons + labels in the Project tool window.</li>
                <li><b>Variant-switcher status-bar widget</b> — one-click switching of the active variant via
                <code>-PkmpFlavor=&lt;name&gt;</code>. Pairs with the v2.2 <code>./gradlew listActiveVariant</code> CLI helper.</li>
                <li><b>Gradle-tool-window task grouping</b> — the 50+ matrix-mode tasks collapse under a single
                "kmpFlavors variants" group, keeping the Gradle tool window clean.</li>
            </ul>
            <p>
                Requires the <a href="https://github.com/MobileByteLabs/kmp-product-flavors"><code>io.github.mobilebytelabs.kmpflavors</code></a>
                Gradle plugin applied on at least one module to activate.
            </p>
            """.trimIndent()
        )

        changeNotes.set(
            """
            <h3>0.1.0 — initial Marketplace release</h3>
            <ul>
                <li>Project-view decoration for per-flavor source sets.</li>
                <li>Variant-switcher status-bar widget.</li>
                <li>Gradle-tool-window matrix-mode task grouping.</li>
            </ul>
            <p>v2.3 plan reference: Phase 5A.</p>
            """.trimIndent()
        )

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = providers.gradleProperty("pluginUntilBuild")
        }

        vendor {
            name = "MobileByteLabs"
            email = "contact@mobilebytelabs.io"
            url = "https://mobilebytelabs.io"
        }
    }

    publishing {
        token = providers.environmentVariable("INTELLIJ_PUBLISH_TOKEN")
        channels = providers.gradleProperty("pluginVersion").map {
            listOf(if (it.contains("-alpha") || it.contains("-beta") || it.contains("-rc")) "eap" else "default")
        }
    }

    pluginVerification {
        ides {
            recommended()
        }
    }

    signing {
        certificateChain = providers.environmentVariable("INTELLIJ_CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("INTELLIJ_PRIVATE_KEY")
        password = providers.environmentVariable("INTELLIJ_PRIVATE_KEY_PASSWORD")
    }
}

tasks {
    test {
        useJUnitPlatform()
    }
}
