// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.internal.Artifact
import com.autonomousapps.internal.utils.bufferWriteJsonSet
import com.autonomousapps.internal.utils.fromJsonSet
import com.autonomousapps.internal.utils.getAndDelete
import com.autonomousapps.internal.utils.toJson
import com.autonomousapps.model.internal.kmp.KlibExploder
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.component.ComponentArtifactIdentifier
import org.gradle.api.artifacts.result.ResolvedArtifactResult
import org.gradle.api.artifacts.result.ResolvedVariantResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.*
import org.gradle.workers.WorkAction
import org.gradle.workers.WorkParameters
import org.gradle.workers.WorkerExecutor
import org.jetbrains.kotlin.library.abi.ExperimentalLibraryAbiReader
import org.jetbrains.kotlin.library.abi.LibraryAbiReader
import java.io.File
import javax.inject.Inject

// TODO(tsr): consider using the InMemoryCache to reduce duplicate work, similar to other cases.
@CacheableTask
public abstract class ExplodeKlibTask @Inject constructor(
  private val workerExecutor: WorkerExecutor,
) : DefaultTask() {

  init {
    description = "Produces a report of all symbols provided by klib dependencies"
  }

  /** `kotlin-compiler-embeddable`, added to the isolated worker classpath. */
  @get:Classpath
  public abstract val kotlinCompilerEmbeddableClasspath: ConfigurableFileCollection

  @get:Input
  public abstract val classpathIds: ListProperty<ComponentArtifactIdentifier>

  @get:Input
  public abstract val classpathVariants: ListProperty<ResolvedVariantResult>

  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFiles
  public abstract val classpathFiles: ListProperty<File>

  internal fun withClasspath(artifacts: Provider<Set<ResolvedArtifactResult>>) {
    classpathIds.set(Artifact.ids(artifacts))
    classpathVariants.set(Artifact.variants(artifacts))
    classpathFiles.set(Artifact.files(artifacts))
  }

  @get:OutputFile
  public abstract val output: RegularFileProperty

  @TaskAction public fun action() {
    // These inputs aren't serializable across the Worker boundary, so we need to deal with them here
    val artifacts = Artifact.sequenced(classpathIds, classpathVariants, classpathFiles)
      .map(Artifact::simplified)
      .toSet()

    workerExecutor.classLoaderIsolation {
      it.classpath.from(kotlinCompilerEmbeddableClasspath)
    }.submit(Action::class.java) {
      it.artifacts.set(artifacts.toJson())
      it.output.set(output)
    }
  }

  public interface Parameters : WorkParameters {
    public val artifacts: Property<String>
    public val output: RegularFileProperty
  }

  @OptIn(ExperimentalLibraryAbiReader::class)
  public abstract class Action : WorkAction<Parameters> {
    override fun execute() {
      val output = parameters.output.getAndDelete()

      val artifacts = parameters.artifacts.get().fromJsonSet<Artifact.Simplified>()

      val explodedKlibs = artifacts.asSequence()
        .mapNotNull { artifact ->
          runCatching { LibraryAbiReader.readAbiInfo(artifact.file) }
            .getOrNull()
            ?.let { KlibExploder.explode(it, artifact.coordinates) }
        }
        .toSortedSet()

      output.bufferWriteJsonSet(explodedKlibs)
    }
  }
}
