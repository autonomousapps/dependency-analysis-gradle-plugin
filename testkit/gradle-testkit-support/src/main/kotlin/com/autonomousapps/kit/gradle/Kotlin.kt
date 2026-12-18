// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle

import com.autonomousapps.kit.gradle.android.AndroidLibraryTarget
import com.autonomousapps.kit.gradle.kotlin.HierarchyTemplate
import com.autonomousapps.kit.gradle.kotlin.KotlinCompilations
import com.autonomousapps.kit.gradle.kotlin.KotlinJvmTarget
import com.autonomousapps.kit.gradle.kotlin.KotlinNativeTarget
import com.autonomousapps.kit.gradle.kotlin.KotlinSourceSets
import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

// TODO(tsr): consider moving to .kotlin package (breaking change)
//  Should probably deprecate because I want to change other parts of this too.
public class Kotlin @JvmOverloads constructor(
  private val jvmToolchain: JvmToolchain? = JvmToolchain.DEFAULT,
  private val androidTarget: AndroidLibraryTarget? = null,
  private val jvmTarget: KotlinJvmTarget? = null,
  private val hierarchyTemplate: HierarchyTemplate? = null,
  private val sourceSets: KotlinSourceSets? = null,
  private val nativeTargets: List<KotlinNativeTarget> = emptyList(),
) : Element.Block {

  override val name: String = "kotlin"

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    jvmToolchain?.render(s)
    jvmTarget?.render(s)
    androidTarget?.render(s)
    nativeTargets.forEach { it.render(s) }
    hierarchyTemplate?.render(s)
    sourceSets?.render(s)
  }

  public class Builder(
    private val buildScript: BuildScript.Builder,
  ) {
    public var jvmToolchain: JvmToolchain? = null

    public var androidLibraryTarget: AndroidLibraryTarget? = null
    public var jvmTarget: KotlinJvmTarget? = null
    public var jvmTargetBuilder: KotlinJvmTarget.Builder? = null
    public var nativeTargets: MutableList<KotlinNativeTarget> = mutableListOf()

    private var androidTargetBuilder: AndroidLibraryTarget.Builder? = null
    private var hierarchyTemplateBuilder: HierarchyTemplate.Builder? = null
    private var sourceSetsBuilder: KotlinSourceSets.Builder? = null

    public fun android(block: (AndroidLibraryTarget.Builder) -> Unit) {
      val androidTargetBuilder = androidTargetBuilder ?: AndroidLibraryTarget.Builder()
      block(androidTargetBuilder)
      this.androidTargetBuilder = androidTargetBuilder
    }

    @Deprecated("Use android", ReplaceWith("android"))
    public fun androidLibrary(block: (AndroidLibraryTarget.Builder) -> Unit) {
      val androidLibraryTargetBuilder = androidTargetBuilder ?: AndroidLibraryTarget.Builder()
      block(androidLibraryTargetBuilder)
      this.androidTargetBuilder = androidLibraryTargetBuilder
    }

    public fun applyDefaultHierarchyTemplate(block: (HierarchyTemplate.Builder) -> Unit) {
      val hierarchyTemplateBuilder = hierarchyTemplateBuilder ?: HierarchyTemplate.Builder(buildScript)
      block(hierarchyTemplateBuilder)
      this.hierarchyTemplateBuilder = hierarchyTemplateBuilder

      buildScript.imports("org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi")
    }

    /**
     * ```
     * kotlin {
     *   // 1
     *   jvm()
     *   // 2
     *   jvm("foo")
     *   // 3
     *   jvm(/* optional artifact name */) {
     *     compilations { ... }
     *   }
     * }
     * ```
     */
    @JvmOverloads
    public fun jvm(artifactName: String? = null, compilations: String? = null) {
      val kotlinCompilations = compilations?.let { KotlinCompilations(it) }
      jvmTarget = KotlinJvmTarget(artifactName = artifactName, compilations = kotlinCompilations)
    }

    /**
     * ```
     * kotlin {
     *   // 1
     *   jvm()
     *   // 2
     *   jvm("foo")
     *   // 3
     *   jvm(/* optional artifact name */) {
     *     compilations { ... }
     *     mainRun {
     *       mainClass = "..."
     *     }
     *   }
     * }
     * ```
     */
    @JvmOverloads
    public fun jvm(artifactName: String? = null, block: (KotlinJvmTarget.Builder) -> Unit) {
      val jvmTargetBuilder = jvmTargetBuilder ?: KotlinJvmTarget.Builder(artifactName)
      block(jvmTargetBuilder)
      this.jvmTargetBuilder = jvmTargetBuilder
    }

    public fun iosArm64() {
      nativeTargets.add(KotlinNativeTarget.iosArm64())
    }

    public fun iosSimulatorArm64() {
      nativeTargets.add(KotlinNativeTarget.iosSimulatorArm64())
    }

    public fun iosX64() {
      nativeTargets.add(KotlinNativeTarget.iosX64())
    }

    public fun sourceSets(block: (KotlinSourceSets.Builder) -> Unit) {
      val sourceSetsBuilder = sourceSetsBuilder ?: KotlinSourceSets.Builder()
      block(sourceSetsBuilder)
      this.sourceSetsBuilder = sourceSetsBuilder
    }

    public fun build(): Kotlin {
      return Kotlin(
        jvmToolchain = jvmToolchain,
        androidTarget = androidTargetBuilder?.build(),
        // TODO(tsr): support multiple jvm() targets
        jvmTarget = jvmTarget ?: jvmTargetBuilder?.build(),
        hierarchyTemplate = hierarchyTemplateBuilder?.build(),
        sourceSets = sourceSetsBuilder?.build(),
        nativeTargets = nativeTargets,
      )
    }
  }

  public companion object {
    /** Deprecated. Use Kotlin.Builder instead. */
    @Deprecated("Use Kotlin.Builder instead.")
    @JvmField
    public val DEFAULT: Kotlin = Kotlin()

    /**
     * This is the JDK target.
     *
     * Deprecated. Use Kotlin.Builder instead.
     */
    @Deprecated("Use Kotlin.Builder instead.")
    @JvmStatic
    public fun ofTarget(target: Int): Kotlin = Kotlin(JvmToolchain(target))
  }
}
