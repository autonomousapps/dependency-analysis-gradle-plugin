// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps

import com.autonomousapps.services.GlobalDslService
import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings

/**
 * ```
 * // settings.gradle[.kts]
 * plugins {
 *   id("com.autonomousapps.build-health") version <<latest>>
 * }
 * ```
 */
public abstract class BuildHealthPlugin : Plugin<Settings> {

  internal companion object {
    const val ID = "com.autonomousapps.build-health"
  }

  override fun apply(target: Settings): Unit = target.run {
    // Create extension
    DependencyAnalysisExtension.of(this)

    // Register service
    GlobalDslService.of(target.gradle).get().setRegisteredOnSettings()

    gradle.lifecycle.beforeProject { p ->
      // Apply by class directly and not by ID.
      // This action can run while projects are still being loaded (e.g. when another settings plugin uses 
      // `gradle.rootProject {}`), and looking up a plugin by ID at that point reads the project classloaders
      // before Gradle has locked them. That breaks configuration cache restoration of build services.
      // https://github.com/gradle/gradle/issues/32622
      p.pluginManager.apply(DependencyAnalysisPlugin::class.java)
    }

    // The version catalog extension won't be available until AFTER this plugin has configured itself, so register a
    // callback for after the project configuration has run.
    // https://github.com/autonomousapps/dependency-analysis-gradle-plugin/issues/1441
    // https://github.com/autonomousapps/dependency-analysis-gradle-plugin/issues/1603
    gradle.lifecycle.afterProject { p ->
      GlobalDslService.of(p).get().withVersionCatalogs(p)
    }
  }
}
