// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.model.internal.kmp

import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation

/**
 * Provides access to all active KMP compilations.
 *
 * Given a project with these targets:
 *
 * ```
 * jvm()
 * iosArm64()
 * android { /* no tests configured */ }
 * ```
 *
 * We'll have these `KmpCompilation`s.
 * ```
 * [
 *   {
 *     "name": "main",
 *     "target": "android",
 *     "platformType": "androidJvm"
 *   },
 *   {
 *     "name": "main",
 *     "target": "iosArm64",
 *     "platformType": "native"
 *   },
 *   {
 *     "name": "main",
 *     "target": "jvm",
 *     "platformType": "jvm"
 *   },
 *   {
 *     "name": "test",
 *     "target": "iosArm64",
 *     "platformType": "native"
 *   },
 *   {
 *     "name": "test",
 *     "target": "jvm",
 *     "platformType": "jvm"
 *   }
 * ]
 * ```
 *
 * nb: only public because it's a task input.
 */
public data class KmpCompilation(
  val name: String,
  val target: String,
  val platformType: String,
) : Comparable<KmpCompilation> {
  internal companion object {
    const val MAIN = "main"
    val IOS_REGEX = """ios.*?Main""".toRegex()

    fun of(compilation: KotlinCompilation<*>) = KmpCompilation(
      name = compilation.name,
      target = compilation.target.name,
      platformType = compilation.platformType.name,
    )

    fun of(serialized: String): KmpCompilation {
      val elements = serialized.split(',')
      require(elements.size == 3) { "Expected three elements. Was '$elements'." }

      return KmpCompilation(
        name = elements[0],
        target = elements[1],
        platformType = elements[2],
      )
    }

    fun serializable(compilation: KotlinCompilation<*>): String {
      return "${compilation.name},${compilation.target.name},${compilation.platformType.name}"
    }
  }

  public fun isMain(): Boolean = name == MAIN

  override fun compareTo(other: KmpCompilation): Int {
    return compareBy(KmpCompilation::name)
      .thenBy(KmpCompilation::target)
      .thenBy(KmpCompilation::platformType)
      .compare(this, other)
  }
}
