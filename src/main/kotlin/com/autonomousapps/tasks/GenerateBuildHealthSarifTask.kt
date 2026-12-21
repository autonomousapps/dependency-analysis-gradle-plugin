// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.TASK_GROUP_DEP
import com.autonomousapps.internal.advice.sarif.SarifReportBuilder
import com.autonomousapps.internal.advice.sarif.SarifSeveritySnapshot
import com.autonomousapps.internal.utils.bufferWriteJson
import com.autonomousapps.internal.utils.fromJson
import com.autonomousapps.internal.utils.getAndDelete
import com.autonomousapps.model.ProjectAdvice
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
public abstract class GenerateBuildHealthSarifTask : DefaultTask() {

  init {
    group = TASK_GROUP_DEP
    description = "Generates a SARIF v2.1.0 report for whole-build dependency advice"
  }

  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFiles
  public abstract val projectHealthReports: ConfigurableFileCollection

  /** Project path to a build-file URI relative to the root project, using `/` separators. */
  @get:Input
  public abstract val buildFileUris: MapProperty<String, String>

  /** Project path to a JSON [SarifSeveritySnapshot]. */
  @get:Input
  public abstract val severityByProject: MapProperty<String, String>

  @get:OutputFile
  public abstract val output: RegularFileProperty

  @TaskAction public fun action() {
    val output = output.getAndDelete()
    val advice = projectHealthReports.files.map { it.fromJson<ProjectAdvice>() }
    val severity = severityByProject.get().mapValues { (_, json) -> json.fromJson<SarifSeveritySnapshot>() }

    val report = SarifReportBuilder(
      projectAdvice = advice,
      buildFileUris = buildFileUris.get(),
      severityByProject = severity,
    ).build()

    output.bufferWriteJson(report, indent = "  ")
  }
}
