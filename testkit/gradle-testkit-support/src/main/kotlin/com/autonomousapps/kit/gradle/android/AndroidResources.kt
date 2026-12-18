// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle.android

import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

/**
 * ```
 * kotlin {
 *   android {
 *     androidResources {
 *       enable = true
 *       resourcePrefix = "myLib_
 *     }
 *   }
 * }
 * ```
 */
public class AndroidResources @JvmOverloads constructor(
  public val enable: Boolean? = null,
  public val resourcePrefix: String? = null,
) : Element.Block {

  override val name: String = "androidResources"

  public val isEmpty: Boolean get() = enable != null && resourcePrefix != null

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    enable?.let { e -> s.line { s.append("enable = ").append(e) } }
    resourcePrefix?.let { rp -> s.line { s.append("resourcePrefix = ").appendQuoted(rp) } }
  }

  public class Builder {
    public var enable: Boolean? = null
    public var resourcePrefix: String? = null

    public fun build(): AndroidResources = AndroidResources(
      enable = enable,
      resourcePrefix = resourcePrefix,
    )
  }

  public companion object {
    @JvmStatic
    public fun enabled(): AndroidResources = AndroidResources(enable = true)

    @JvmStatic
    public fun resourcePrefix(resourcePrefix: String): AndroidResources {
      return AndroidResources(resourcePrefix = resourcePrefix)
    }
  }
}
