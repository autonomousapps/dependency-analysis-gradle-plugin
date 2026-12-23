// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal

import org.gradle.api.NamedDomainObjectProvider
import org.gradle.api.artifacts.ArtifactCollection
import org.gradle.api.artifacts.ArtifactView
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedArtifactResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.attributes.Attribute
import org.gradle.api.attributes.Category
import org.gradle.api.provider.Provider
import org.gradle.internal.component.local.model.OpaqueComponentArtifactIdentifier

/**
 * This is different from [org.gradle.api.attributes.Category.CATEGORY_ATTRIBUTE], which has type
 * `Category` (cf `String`).
 */
internal val CATEGORY = Attribute.of("org.gradle.category", String::class.java)

private val attributeKey = Attribute.of("artifactType", String::class.java)

internal fun Configuration.artifactsFor(attrValue: String): ArtifactCollection = artifactViewFor(attrValue).artifacts

internal fun NamedDomainObjectProvider<Configuration>.resolvedArtifactsFor(attrValue: String): Provider<Set<ResolvedArtifactResult>> {
  return flatMap { c -> c.artifactsFor(attrValue).resolvedArtifacts }
}

/** Captures things like the Gradle version catalog and Gradle API jar. */
internal fun NamedDomainObjectProvider<Configuration>.resolvedOpaqueComponentArtifacts(): Provider<Set<ResolvedArtifactResult>> {
  return flatMap { c ->
    c.incoming.artifactView { view ->
      view
        .componentFilter { id -> id is OpaqueComponentArtifactIdentifier }
        .lenient(true)
    }.artifacts.resolvedArtifacts
  }
}

private fun Configuration.artifactViewFor(attrValue: String): ArtifactView = incoming.artifactView {
  it.attributes.attribute(attributeKey, attrValue)
  it.lenient(true)
}

internal fun Configuration.externalArtifactsFor(attrValue: String): ArtifactCollection =
  externalArtifactViewFor(attrValue).artifacts

private fun Configuration.externalArtifactViewFor(attrValue: String): ArtifactView = incoming.artifactView {
  it.attributes.attribute(attributeKey, attrValue)
  it.lenient(true)
  // Only resolve external dependencies! Without this, all project dependencies will get _compiled_.
  it.componentFilter { id -> id is ModuleComponentIdentifier }
}

/**
 * Returns true if any of the variants are a kind of platform.
 */
internal fun ResolvedDependencyResult.isJavaPlatform(): Boolean = selected.variants.any { variant ->
  val category = variant.attributes.getAttribute(CATEGORY)
  category == Category.REGULAR_PLATFORM || category == Category.ENFORCED_PLATFORM
}

internal object ArtifactAttributes {
  const val ANDROID_CLASSES_JAR = "android-classes"
  const val ANDROID_JNI = "android-jni"
  const val ANDROID_LINT = "android-lint"
  const val DYLIB = "dylib"

  /**
   * Some KMP/native libraries (local projects?) are published with `artifactType="klib"`...
   *
   * @see [ORG_JETBRAINS_KOTLIN_KLIB]
   */
  const val KLIB = "klib"

  /**
   * ...and others are published with `artifactType="org.jetbrains.kotlin.klib"`.
   *
   * @see [KLIB]
   */
  const val ORG_JETBRAINS_KOTLIN_KLIB = "org.jetbrains.kotlin.klib"

  /** This is only available on the _runtime_ classpath. */
  const val ANDROID_ASSETS = "android-assets"
}
