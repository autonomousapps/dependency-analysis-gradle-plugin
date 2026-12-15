// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.model.internal.intermediates.consumer

import com.autonomousapps.internal.utils.LexicographicIterableComparator
import com.squareup.moshi.JsonClass

/**
 * The same as `producer.ExplodedKlib`, but *without* `coordinates` (which are always for `this` project), and *with*
 * [relativePath].
 *
 * @see [com.autonomousapps.model.internal.intermediates.producer.ExplodedKlib]
 */
@JsonClass(generateAdapter = false)
internal data class LocalKlib(
  val relativePath: String,
  val uniqueName: String,
  val platformTargets: Set<String>,
  /**
   * A flattened set of all symbols across all declarations (classes, properties, functions, enums), including value
   * parameters, type arguments, and return types.
   */
  val symbols: Set<String>,
) : Comparable<LocalKlib> {
  override fun compareTo(other: LocalKlib): Int {
    return compareBy(LocalKlib::uniqueName)
      .thenBy(LexicographicIterableComparator()) { it.platformTargets }
      .compare(this, other)
  }
}
