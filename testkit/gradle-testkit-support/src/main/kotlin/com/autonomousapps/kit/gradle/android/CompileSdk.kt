// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle.android

import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

public class CompileSdk @JvmOverloads constructor(
  public val release: Int,
  public val minorApiLevel: Int? = null,
  public val sdkExtension: Int? = null,
) : Element.Block {

  override val name: String = "compileSdk"

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    if (minorApiLevel == null && sdkExtension == null) {
      s.line { s.append("version = release($release)") }
    } else {
      s.block("version = release($release)") {
        minorApiLevel?.let { mal -> s.line { s.append("minorApiLevel = ").append(mal) } }
        sdkExtension?.let { se -> s.line { s.append("sdkExtension = ").append(se) } }
      }
    }
  }

  public class Builder(public var release: Int) {
    public var minorApiLevel: Int? = null
    public var sdkExtension: Int? = null

    public fun build(): CompileSdk = CompileSdk(
      release = release,
      minorApiLevel = minorApiLevel,
      sdkExtension = sdkExtension,
    )
  }
}
