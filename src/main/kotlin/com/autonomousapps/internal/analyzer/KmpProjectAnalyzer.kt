// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.analyzer

import com.autonomousapps.internal.ArtifactAttributes
import com.autonomousapps.internal.OutputPaths
import com.autonomousapps.internal.classloading.KotlinCompilerEmbeddableClasspath
import com.autonomousapps.internal.classloading.KotlinMetadataClasspath
import com.autonomousapps.internal.resolvedArtifactsFor
import com.autonomousapps.internal.utils.capitalizeSafely
import com.autonomousapps.model.source.KmpSourceKind
import com.autonomousapps.model.source.SourceKind
import com.autonomousapps.tasks.*
import org.gradle.api.Project
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation

internal class KmpProjectAnalyzer(
  project: Project,
  private val compilation: KotlinCompilation<*>,
  private val findKmpSourcesTask: TaskProvider<FindKmpSourcesTask>,
  private val hasAbi: Boolean,
) : AbstractDependencyAnalyzer(project, findKmpSourcesTask) {

  override val flavorName: String? = null
  override val buildType: String? = null
  override val sourceKind: SourceKind = KmpSourceKind.of(compilation)
  override val variantName: String = compilation.disambiguatedName
  override val taskNameSuffix: String = variantName.capitalizeSafely()

  override val compileConfigurationName = compilation.compileDependencyConfigurationName
  override val runtimeConfigurationName = compilation.runtimeDependencyConfigurationName ?: KmpSourceKind.NOT_AVAILABLE
  override val kaptConfigurationName = "kapt"
  override val annotationProcessorConfigurationName = "annotationProcessor"

  override val attributeValueJar = "jar"

  override val isDataBindingEnabled: Provider<Boolean> = project.provider { false }
  override val isViewBindingEnabled: Provider<Boolean> = project.provider { false }

  override val outputPaths = OutputPaths(project, variantName)

  private val classesDirs: Provider<FileCollection> = project.provider { compilation.output.classesDirs }

  private val kotlinCompilerEmbeddable = KotlinCompilerEmbeddableClasspath.of(project)

  override fun registerByteCodeSourceExploderTask(): TaskProvider<ClassListExploderTask> {
    return project.tasks.register("explodeByteCodeSource$taskNameSuffix", ClassListExploderTask::class.java) { t ->
      t.classes.setFrom(classesDirs)
      t.kotlinCompilation.set(compilation.disambiguatedName)
      t.kmpSources.set(findKmpSourcesTask.flatMap { it.output })
      t.kmpSourceGraph.set(findKmpSourcesTask.flatMap { it.outputGraph })
      t.output.set(outputPaths.explodingBytecodePath)
    }
  }

  override fun registerCodeSourceExploderTask(): TaskProvider<out CodeSourceExploderTask> {
    return project.tasks.register("explodeCodeSource$taskNameSuffix", JvmCodeSourceExploderTask::class.java) { t ->
      t.kotlinCompilation.set(compilation.disambiguatedName)
      t.kmpSources.set(findKmpSourcesTask.flatMap { it.output })

      // TODO(tsr): fix discovery of source files in non-KMP projects
      @OptIn(ExperimentalKotlinGradlePluginApi::class) // KGP 2.3+
      t.kotlinSource.setFrom(compilation.allKotlinSourceSets.map { sourceSet -> sourceSet.allKotlinSources })
      t.output.set(outputPaths.explodedSourcePath)
    }
  }

  override fun registerAbiAnalysisTask(abiExclusions: Provider<String>): TaskProvider<AbiAnalysisTask>? {
    if (!hasAbi) return null

    return project.tasks.register("abiAnalysis$taskNameSuffix", AbiAnalysisTask::class.java) { t ->
      t.classes.setFrom(classesDirs)
      t.kotlinCompilation.set(compilation.disambiguatedName)
      t.kmpSources.set(findKmpSourcesTask.flatMap { it.output })
      t.exclusions.set(abiExclusions)
      t.kotlinMetadataClasspath.setFrom(KotlinMetadataClasspath.of(project))
      t.output.set(outputPaths.abiJvmPath)
      t.abiDump.set(outputPaths.abiDumpPath)
    }
  }

  override fun registerAbiAnalysisForKlibTask(): TaskProvider<AbiAnalysisForKlibTask>? {
    if (!hasAbi) return null

    return project.tasks.register("abiAnalysisForKlib$taskNameSuffix", AbiAnalysisForKlibTask::class.java) { t ->
      t.classes.setFrom(classesDirs)
      t.kotlinCompilerEmbeddableClasspath.setFrom(kotlinCompilerEmbeddable)
      t.output.set(outputPaths.abiKlibPath)
    }
  }

  override fun registerFindNativeLibsTask(): TaskProvider<FindNativeLibsTask> {
    return project.tasks.register("findNativeLibs$taskNameSuffix", FindNativeLibsTask::class.java) { t ->
      t.withDylibs(
        project.configurations.named(compileConfigurationName).resolvedArtifactsFor(ArtifactAttributes.DYLIB)
      )
      t.output.set(outputPaths.nativeDependenciesPath)
    }
  }

  override fun registerExplodedKlibsTask(): TaskProvider<ExplodeKlibTask> {
    return project.tasks.register("explodeKlibs$taskNameSuffix", ExplodeKlibTask::class.java) { t ->
      t.kotlinCompilerEmbeddableClasspath.setFrom(kotlinCompilerEmbeddable)
      t.withClasspath(
        project.configurations.named(compileConfigurationName).resolvedArtifactsFor(ArtifactAttributes.KLIB)
      )
      t.output.set(outputPaths.explodedKlibsPath)
    }
  }
}
