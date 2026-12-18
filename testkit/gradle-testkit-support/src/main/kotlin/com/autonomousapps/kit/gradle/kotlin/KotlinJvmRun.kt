// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle.kotlin

import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

public class KotlinJvmRun(
  public val mainClass: String,
) : Element.Block {

  override val name: String = "mainRun"

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    s.line {
      s.append("mainClass = \"$mainClass\"")
    }
  }

  public class Builder {
    public var mainClass: String? = null

    public fun build(): KotlinJvmRun = KotlinJvmRun(
      mainClass = requireNotNull(mainClass) { "'mainClass' is null" }
    )
  }
}
