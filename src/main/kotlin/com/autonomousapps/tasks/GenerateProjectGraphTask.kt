// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.internal.graph.GraphViewBuilder
import com.autonomousapps.internal.graph.GraphWriter
import com.autonomousapps.internal.graph.stripVariants
import com.autonomousapps.internal.graph.plus
import com.autonomousapps.internal.utils.GraphAdapter.GraphContainer
import com.autonomousapps.internal.utils.bufferWriteJson
import com.autonomousapps.internal.utils.getAndDelete
import com.autonomousapps.model.Coordinates
import com.google.common.graph.Graph
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.*

@CacheableTask
public abstract class GenerateProjectGraphTask : DefaultTask() {

  init {
    description = "Generates several graph views of this project's local dependency graph"
  }

  internal companion object {
    const val PROJECT_COMBINED_CLASSPATH_JSON = "project-combined-classpath.json"
    const val PROJECT_COMPILE_CLASSPATH_GV = "project-compile-classpath.gv"
    const val PROJECT_RUNTIME_CLASSPATH_GV = "project-runtime-classpath.gv"
    const val PROJECT_COMBINED_CLASSPATH_GV = "project-combined-classpath.gv"
  }

  @get:Input
  public abstract val buildPath: Property<String>

  @get:Input
  public abstract val compileClasspath: Property<ResolvedComponentResult>

  @get:Optional
  @get:Input
  public abstract val runtimeClasspath: Property<ResolvedComponentResult>

  @get:OutputDirectory
  public abstract val output: DirectoryProperty

  @TaskAction public fun action() {
    val compileOutput = output.file(PROJECT_COMPILE_CLASSPATH_GV).getAndDelete()
    val runtimeOutput = output.file(PROJECT_RUNTIME_CLASSPATH_GV).getAndDelete()
    val combinedOutput = output.file(PROJECT_COMBINED_CLASSPATH_GV).getAndDelete()
    val combinedJsonOutput = output.file(PROJECT_COMBINED_CLASSPATH_JSON).getAndDelete()
    val compileTopOutput = output.file("project-compile-classpath-topological.txt").getAndDelete()
    val runtimeTopOutput = output.file("project-runtime-classpath-topological.txt").getAndDelete()

    val compileGraph = GraphViewBuilder(
      root = compileClasspath.get(),
      fileCoordinates = emptySet(),
      localOnly = true,
    ).graph

    val runtimeClasspath = runtimeClasspath.orNull
    var runtimeGraph: Graph<Coordinates>? = null
    if (runtimeClasspath != null) {
      runtimeGraph = GraphViewBuilder(
        root = runtimeClasspath,
        fileCoordinates = emptySet(),
        localOnly = true,
      ).graph
    }

    val graphWriter = GraphWriter(buildPath.get())
    val buildPath = buildPath.get()

    // Write graphs
    compileOutput.writeText(graphWriter.toDot(compileGraph))
    runtimeGraph?.let { runtimeOutput.writeText(graphWriter.toDot(it)) }

    // Write out combined compile + runtime graph
    val combinedGraph = if (runtimeGraph != null) {
      compileGraph.stripVariants(buildPath) + runtimeGraph.stripVariants(buildPath)
    } else {
      compileGraph.stripVariants(buildPath)
    }
    combinedOutput.writeText(graphWriter.toDot(combinedGraph))
    combinedJsonOutput.bufferWriteJson(GraphContainer(combinedGraph))

    // Write topological sorts
    compileTopOutput.writeText(graphWriter.topological(compileGraph))
    runtimeGraph?.let { runtimeTopOutput.writeText(graphWriter.topological(it)) }
  }
}
