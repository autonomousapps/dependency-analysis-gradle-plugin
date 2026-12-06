// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.arguments

import org.gradle.process.CommandLineArgumentProvider
import org.gradle.api.provider.Provider

internal class RepoAndVersionArgumentProvider(
  private val repo: String,
  private val version: Provider<String>,
) : CommandLineArgumentProvider {
  override fun asArguments(): Iterable<String> {
    return listOf(
      "-Dcom.autonomousapps.plugin-under-test.repo=$repo",
      "-Dcom.autonomousapps.plugin-under-test.version=${version.get()}",
    )
  }
}
