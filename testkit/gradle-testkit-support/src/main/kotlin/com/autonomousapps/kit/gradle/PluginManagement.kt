// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle

import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

public class PluginManagement(
  public val repositories: Repositories,
) : Element.Block {

  override val name: String = "pluginManagement"

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    repositories.render(s)
  }

  public operator fun plus(other: Repositories): PluginManagement = PluginManagement(repositories + other)

  public companion object {
    @JvmField
    public val DEFAULT: PluginManagement = PluginManagement(
      repositories = Repositories.DEFAULT_PLUGINS_MIRROR_US
    )
  }
}
