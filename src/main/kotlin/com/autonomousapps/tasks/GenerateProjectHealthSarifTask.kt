// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.TASK_GROUP_DEP
import com.autonomousapps.extension.Behavior
import com.autonomousapps.internal.advice.sarif.SarifReportBuilder
import com.autonomousapps.internal.advice.sarif.SarifSeveritySnapshot
import com.autonomousapps.internal.utils.bufferWriteJson
import com.autonomousapps.internal.utils.fromJson
import com.autonomousapps.internal.utils.getAndDelete
import com.autonomousapps.model.ProjectAdvice
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
public abstract class GenerateProjectHealthSarifTask : DefaultTask() {

  init {
    group = TASK_GROUP_DEP
    description = "Generates a SARIF v2.1.0 report for this project's dependency advice"
  }

  @get:PathSensitive(PathSensitivity.NONE)
  @get:InputFile
  public abstract val projectAdvice: RegularFileProperty

  @get:Input
  public abstract val projectPath: Property<String>

  @get:Input
  public abstract val buildFileUri: Property<String>

  @get:Input
  public abstract val anyBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val unusedDependenciesBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val usedTransitiveDependenciesBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val incorrectConfigurationBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val unusedProcsBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val compileOnlyBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val runtimeOnlyBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val duplicateClassWarningsBehavior: ListProperty<Behavior>

  @get:Input
  public abstract val redundantPluginsBehavior: Property<Behavior>

  @get:Input
  public abstract val moduleStructureBehavior: Property<Behavior>

  @get:OutputFile
  public abstract val output: RegularFileProperty

  @TaskAction public fun action() {
    val output = output.getAndDelete()
    val advice = projectAdvice.fromJson<ProjectAdvice>()
    val severity = SarifSeveritySnapshot.from(
      anyBehavior = anyBehavior.get(),
      unusedDependenciesBehavior = unusedDependenciesBehavior.get(),
      usedTransitiveDependenciesBehavior = usedTransitiveDependenciesBehavior.get(),
      incorrectConfigurationBehavior = incorrectConfigurationBehavior.get(),
      compileOnlyBehavior = compileOnlyBehavior.get(),
      runtimeOnlyBehavior = runtimeOnlyBehavior.get(),
      unusedProcsBehavior = unusedProcsBehavior.get(),
      duplicateClassWarningsBehavior = duplicateClassWarningsBehavior.get(),
      redundantPluginsBehavior = redundantPluginsBehavior.get(),
      moduleStructureBehavior = moduleStructureBehavior.get(),
    )

    val report = SarifReportBuilder(
      projectAdvice = listOf(advice),
      buildFileUris = mapOf(projectPath.get() to buildFileUri.get()),
      severityByProject = mapOf(projectPath.get() to severity),
    ).build()

    output.bufferWriteJson(report, indent = "  ")
  }
}
