// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.advice.sarif

import com.autonomousapps.extension.IssueHandler
import com.autonomousapps.internal.utils.toJson
import org.gradle.api.Project
import java.io.File

internal fun Project.buildFileUriRelativeTo(rootDir: File): String {
  val candidate = when {
    buildFile.exists() -> buildFile
    projectDir.resolve("build.gradle.kts").exists() -> projectDir.resolve("build.gradle.kts")
    projectDir.resolve("build.gradle").exists() -> projectDir.resolve("build.gradle")
    else -> buildFile
  }
  return candidate.relativeTo(rootDir).invariantSeparatorsPath
}

internal fun IssueHandler.sarifSeveritySnapshot(projectPath: String): SarifSeveritySnapshot {
  return SarifSeveritySnapshot.from(
    anyBehavior = anyIssueFor(projectPath).map { it.get() },
    unusedDependenciesBehavior = unusedDependenciesIssueFor(projectPath).map { it.get() },
    usedTransitiveDependenciesBehavior = usedTransitiveDependenciesIssueFor(projectPath).map { it.get() },
    incorrectConfigurationBehavior = incorrectConfigurationIssueFor(projectPath).map { it.get() },
    compileOnlyBehavior = compileOnlyIssueFor(projectPath).map { it.get() },
    runtimeOnlyBehavior = runtimeOnlyIssueFor(projectPath).map { it.get() },
    unusedProcsBehavior = unusedAnnotationProcessorsIssueFor(projectPath).map { it.get() },
    duplicateClassWarningsBehavior = onDuplicateClassWarnings(projectPath).map { it.get() },
    redundantPluginsBehavior = redundantPluginsIssueFor(projectPath).get(),
    moduleStructureBehavior = moduleStructureIssueFor(projectPath).get(),
  )
}

internal fun IssueHandler.sarifSeverityJson(projectPath: String): String = sarifSeveritySnapshot(projectPath).toJson()
