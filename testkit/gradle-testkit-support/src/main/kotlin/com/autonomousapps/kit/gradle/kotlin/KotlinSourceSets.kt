// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle.kotlin

import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

public class KotlinSourceSets(
  private val sourceSets: List<KotlinSourceSet>,
) : Element.Block {

  override val name: String = "sourceSets"

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    sourceSets.forEach { sourceSet ->
      sourceSet.render(s)
    }
  }

  public class Builder {
    public var sourceSets: List<KotlinSourceSet>? = null
    private val sourceSetsBuilders = mutableMapOf<String, KotlinSourceSet.Builder>()

    /** Configure the default "commonMain" source set. */
    public fun commonMain(block: (KotlinSourceSet.Builder) -> Unit) {
      named("commonMain", block)
    }

    /** Configure the default "commonTest" source set. */
    public fun commonTest(block: (KotlinSourceSet.Builder) -> Unit) {
      named("commonTest", block)
    }

    /** Configure the default "androidMain" source set. */
    public fun androidMain(block: (KotlinSourceSet.Builder) -> Unit) {
      named("androidMain", block)
    }

    /** Configure the default "androidDeviceTest" source set. */
    public fun androidDeviceTest(block: (KotlinSourceSet.Builder) -> Unit) {
      named("androidDeviceTest", true, block)
    }

    /** Configure the default "androidHostTest" source set. */
    public fun androidHostTest(block: (KotlinSourceSet.Builder) -> Unit) {
      named("androidHostTest", true, block)
    }

    /** Configure the default "jvmMain" source set. */
    public fun jvmMain(block: (KotlinSourceSet.Builder) -> Unit) {
      named("jvmMain", block)
    }

    /** Configure the default "jvmTest" source set. */
    public fun jvmTest(block: (KotlinSourceSet.Builder) -> Unit) {
      named("jvmTest", block)
    }

    /** Configure the default "nativeMain" source set. */
    public fun nativeMain(block: (KotlinSourceSet.Builder) -> Unit) {
      named("nativeMain", block)
    }

    /** Configure the default "iosMain" source set. */
    public fun iosMain(block: (KotlinSourceSet.Builder) -> Unit) {
      named("iosMain", block)
    }

    /** Create and configure a custom source set named [name]. */
    public fun named(name: String, block: (KotlinSourceSet.Builder) -> Unit) {
      val builder = sourceSetsBuilders.computeIfAbsent(name) { KotlinSourceSet.Builder(name) }
      block(builder)
    }

    /** Create and configure a custom source set named [name], using `getByName()`. */
    public fun named(name: String, get: Boolean, block: (KotlinSourceSet.Builder) -> Unit) {
      val builder = sourceSetsBuilders.computeIfAbsent(name) { KotlinSourceSet.Builder(name, get) }
      block(builder)
    }

    public fun build(): KotlinSourceSets {
      return KotlinSourceSets(
        sourceSets = sourceSetsBuilders.values.map { it.build() },
      )
    }
  }
}
