// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.internal.externalArtifactsFor
import com.autonomousapps.internal.graph.GraphViewBuilder
import com.autonomousapps.internal.utils.getAndDelete
import com.autonomousapps.internal.utils.mapNotNullToSet
import com.autonomousapps.internal.utils.toCoordinates
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.ModuleCoordinates
import org.gradle.api.DefaultTask
import org.gradle.api.NamedDomainObjectProvider
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.FileCollectionDependency
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.*

@CacheableTask
public abstract class ResolveExternalDependenciesTask : DefaultTask() {

  init {
    description = "Resolves external dependencies for a classpath."
  }

  @get:Input
  public abstract val classpathResult: Property<ResolvedComponentResult>

  @get:Internal
  public abstract val classpathFileCoordinates: SetProperty<Coordinates>

  @get:PathSensitive(PathSensitivity.NAME_ONLY)
  @get:InputFiles
  public abstract val files: ConfigurableFileCollection

  /** Output in flat txt format for external dependencies on compile and runtime classpaths. */
  @get:OutputFile
  public abstract val output: RegularFileProperty

  internal fun configureTask(
    classpath: NamedDomainObjectProvider<Configuration>,
    jarAttr: String,
  ) {
    classpathResult.set(classpath.flatMap { it.incoming.resolutionResult.rootComponent })
    classpathFileCoordinates.set(
      classpath.map { c ->
        c.allDependencies
          .filterIsInstance<FileCollectionDependency>()
          .mapNotNullToSet { it.toCoordinates() }
      }
    )

    files.setFrom(classpath.map { it.externalArtifactsFor(jarAttr).artifactFiles })
  }

  @TaskAction public fun action() {
    val output = output.getAndDelete()

    val graph = GraphViewBuilder(classpathResult.get(), classpathFileCoordinates.get()).graph

    val dependencies = graph.nodes().asSequence()
      .filterIsInstance<ModuleCoordinates>()
      .toSortedSet()

    output.writeText(dependencies.joinToString(separator = "\n") { it.gav() })
  }
}
