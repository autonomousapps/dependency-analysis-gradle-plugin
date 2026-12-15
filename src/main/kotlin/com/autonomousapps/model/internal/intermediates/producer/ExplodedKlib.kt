// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.model.internal.intermediates.producer

import com.autonomousapps.internal.utils.LexicographicIterableComparator
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.internal.Capability
import com.autonomousapps.model.internal.KlibCapability
import com.squareup.moshi.JsonClass

/** @see [com.autonomousapps.model.internal.intermediates.consumer.LocalKlib] */
@JsonClass(generateAdapter = false)
internal data class ExplodedKlib(
  override val coordinates: Coordinates,
  val uniqueName: String,
  val platformTargets: Set<String>,
  /**
   * A flattened set of all symbols across all declarations (classes, properties, functions, enums), including value
   * parameters, type arguments, and return types.
   */
  val symbols: Set<String>,
) : DependencyView<ExplodedKlib> {

  override fun compareTo(other: ExplodedKlib): Int {
    return compareBy(ExplodedKlib::coordinates)
      .thenBy(ExplodedKlib::uniqueName)
      .thenBy(LexicographicIterableComparator()) { it.platformTargets }
      .thenBy(LexicographicIterableComparator()) { it.symbols }
      .compare(this, other)
  }

  // TODO(tsr): check that all `toCapabilities()` functions return sorted lists.
  override fun toCapabilities(): List<Capability> {
    return listOf(KlibCapability.newInstance(uniqueName, platformTargets, symbols))
  }
}
