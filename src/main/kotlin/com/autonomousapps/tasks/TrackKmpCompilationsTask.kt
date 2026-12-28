// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.internal.NoVariantOutputPaths
import com.autonomousapps.internal.utils.bufferWriteJsonSet
import com.autonomousapps.internal.utils.getAndDelete
import com.autonomousapps.internal.utils.mapToOrderedSet
import com.autonomousapps.model.internal.kmp.KmpCompilation
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.*

@CacheableTask
public abstract class TrackKmpCompilationsTask : DefaultTask() {

  init {
    description = "Write a report of all KMP compilations, along with their target and platform type"
  }

  internal companion object {
    fun register(project: Project): TaskProvider<TrackKmpCompilationsTask> {
      val outputPaths = NoVariantOutputPaths(project)

      return project.tasks.register("trackKmpCompilations", TrackKmpCompilationsTask::class.java) { t ->
        t.kmpCompilations.convention(emptyList())
        t.output.set(outputPaths.kmpCompilationsPath)
      }
    }
  }

  @get:Input
  public abstract val kmpCompilations: ListProperty<String>

  @get:OutputFile
  public abstract val output: RegularFileProperty

  @TaskAction public fun action() {
    val output = output.getAndDelete()

    val kmpCompilations = kmpCompilations.get().mapToOrderedSet { KmpCompilation.of(it) }

    output.bufferWriteJsonSet(kmpCompilations)
  }
}
