// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.classloading

import com.autonomousapps.artifacts.dependencyScopeConfiguration
import com.autonomousapps.artifacts.resolvableConfiguration
import com.autonomousapps.internal.BuildConfig
import org.gradle.api.NamedDomainObjectProvider
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ExternalModuleDependency

internal object KotlinCompilerEmbeddableClasspath {
  private const val DEPENDENCY_SCOPE = "dependencyAnalysisKotlinCompilerEmbeddable"
  private const val RESOLVABLE = "${DEPENDENCY_SCOPE}Classpath"

  /**
   * Registers the dependency-scope and resolvable configurations for this project. Must be called once at plugin-apply
   * time, before any task that calls [of] is registered.
   */
  fun register(project: Project) {
    val scope = project.dependencyScopeConfiguration(DEPENDENCY_SCOPE)
    scope.configure { configuration ->
      configuration.defaultDependencies { deps ->
        val dep = project.dependencies.create(
          "org.jetbrains.kotlin:kotlin-compiler-embeddable:${BuildConfig.KOTLIN_COMPILER_VERSION}"
        ) as ExternalModuleDependency
        // This is copy-pasted from KotlinMetadataClasspath. I don't think I need it here, but I don't think it hurts,
        // either. Leaving for consistency.
        // The stdlib is inherited from DAGP's own (capped) classpath; don't drag a newer one onto the worker classpath.
        dep.exclude(mapOf("group" to "org.jetbrains.kotlin", "module" to "kotlin-stdlib"))
        deps.add(dep)
      }
    }
    project.resolvableConfiguration(RESOLVABLE, scope) { c ->
      c.description = "kotlin-compiler-embeddable, supplied to classloader-isolated DAGP workers."
    }
  }

  /** Returns the resolvable configuration as a lazy provider suitable for a task input. */
  fun of(project: Project): NamedDomainObjectProvider<out Configuration> = project.configurations.named(RESOLVABLE)
}
