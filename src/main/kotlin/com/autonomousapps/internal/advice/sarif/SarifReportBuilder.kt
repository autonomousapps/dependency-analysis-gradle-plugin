// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.advice.sarif

import com.autonomousapps.internal.BuildConfig
import com.autonomousapps.model.Advice
import com.autonomousapps.model.AndroidScore
import com.autonomousapps.model.DuplicateClass
import com.autonomousapps.model.ModuleAdvice
import com.autonomousapps.model.PluginAdvice
import com.autonomousapps.model.ProjectAdvice

/**
 * Converts [ProjectAdvice] into a SARIF v2.1.0 report.
 *
 * @param buildFileUris project path to a URI/relative path of that module's build file, when known.
 * @param severityByProject per-project severity snapshot; missing entries default to warning.
 */
internal class SarifReportBuilder(
  private val projectAdvice: Collection<ProjectAdvice>,
  private val buildFileUris: Map<String, String> = emptyMap(),
  private val severityByProject: Map<String, SarifSeveritySnapshot> = emptyMap(),
  private val toolVersion: String = BuildConfig.PLUGIN_VERSION,
) {

  fun build(): SarifReport {
    val results = projectAdvice
      .sortedBy { it.projectPath }
      .flatMap { advice -> resultsFor(advice) }

    return SarifReport(
      runs = listOf(
        SarifRun(
          tool = SarifTool(
            driver = SarifDriver(
              name = SarifRules.TOOL_NAME,
              informationUri = SarifRules.INFORMATION_URI,
              version = toolVersion,
              rules = SarifRules.all,
            )
          ),
          results = results,
        )
      )
    )
  }

  private fun resultsFor(advice: ProjectAdvice): List<SarifResult> {
    val severity = severityByProject[advice.projectPath] ?: SarifSeveritySnapshot()
    val locations = locationsFor(advice.projectPath)
    val results = mutableListOf<SarifResult>()

    advice.dependencyAdvice.sorted().forEach { dependencyAdvice ->
      results += dependencyResult(advice.projectPath, dependencyAdvice, severity, locations)
    }
    advice.pluginAdvice.sorted().forEach { pluginAdvice ->
      results += pluginResult(advice.projectPath, pluginAdvice, severity, locations)
    }
    advice.moduleAdvice.sorted().forEach { moduleAdvice ->
      moduleResult(advice.projectPath, moduleAdvice, severity, locations)?.let { results += it }
    }
    advice.warning.duplicateClasses.sorted().forEach { duplicateClass ->
      results += duplicateClassResult(advice.projectPath, duplicateClass, severity, locations)
    }

    return results
  }

  private fun dependencyResult(
    projectPath: String,
    advice: Advice,
    severity: SarifSeveritySnapshot,
    locations: List<SarifLocation>,
  ): SarifResult {
    val coordinates = advice.coordinates.gav()
    val (ruleId, adviceType, message) = classify(advice, coordinates)
    return SarifResult(
      ruleId = ruleId,
      level = severity.levelFor(adviceType),
      message = SarifMessage(message),
      locations = locations,
      properties = SarifResultProperties(
        projectPath = projectPath,
        adviceType = adviceType,
        dependencyCoordinates = coordinates,
        fromConfiguration = advice.fromConfiguration,
        toConfiguration = advice.toConfiguration,
      ),
    )
  }

  private fun classify(advice: Advice, coordinates: String): Triple<String, String, String> {
    return when {
      advice.isProcessor() -> Triple(
        SarifRules.UNUSED_ANNOTATION_PROCESSOR,
        SarifAdviceType.ANNOTATION_PROCESSOR,
        "Remove unused annotation processor $coordinates from ${advice.fromConfiguration}.",
      )
      advice.isCompileOnly() -> Triple(
        SarifRules.COMPILE_ONLY,
        SarifAdviceType.COMPILE_ONLY,
        "Declare $coordinates as ${advice.toConfiguration} (was ${advice.fromConfiguration}).",
      )
      advice.isChangeToRuntimeOnly() -> Triple(
        SarifRules.RUNTIME_ONLY,
        SarifAdviceType.RUNTIME_ONLY,
        "Declare $coordinates as ${advice.toConfiguration} (was ${advice.fromConfiguration}).",
      )
      advice.isRemove() -> Triple(
        SarifRules.UNUSED_DEPENDENCY,
        SarifAdviceType.UNUSED,
        "Remove unused dependency $coordinates from ${advice.fromConfiguration}.",
      )
      advice.isAdd() -> Triple(
        SarifRules.USED_TRANSITIVE_DEPENDENCY,
        SarifAdviceType.USED_TRANSITIVE,
        "Declare used transitive dependency $coordinates on ${advice.toConfiguration}.",
      )
      advice.isChange() -> Triple(
        SarifRules.INCORRECT_CONFIGURATION,
        SarifAdviceType.INCORRECT_CONFIGURATION,
        "Move $coordinates from ${advice.fromConfiguration} to ${advice.toConfiguration}.",
      )
      else -> Triple(
        SarifRules.INCORRECT_CONFIGURATION,
        SarifAdviceType.INCORRECT_CONFIGURATION,
        "Update dependency $coordinates.",
      )
    }
  }

  private fun pluginResult(
    projectPath: String,
    advice: PluginAdvice,
    severity: SarifSeveritySnapshot,
    locations: List<SarifLocation>,
  ): SarifResult {
    return SarifResult(
      ruleId = SarifRules.REDUNDANT_PLUGIN,
      level = severity.levelFor(SarifAdviceType.REDUNDANT_PLUGIN),
      message = SarifMessage("Remove redundant plugin ${advice.redundantPlugin}: ${advice.reason}."),
      locations = locations,
      properties = SarifResultProperties(
        projectPath = projectPath,
        adviceType = SarifAdviceType.REDUNDANT_PLUGIN,
        pluginId = advice.redundantPlugin,
      ),
    )
  }

  private fun moduleResult(
    projectPath: String,
    advice: ModuleAdvice,
    severity: SarifSeveritySnapshot,
    locations: List<SarifLocation>,
  ): SarifResult? {
    if (advice !is AndroidScore || !advice.couldBeJvm()) return null

    val message = if (advice.shouldBeJvm()) {
      "This project doesn't use any Android features and should be a JVM project."
    } else {
      "This project uses limited Android features and could be a JVM project."
    }

    return SarifResult(
      ruleId = SarifRules.MODULE_STRUCTURE,
      level = severity.levelFor(SarifAdviceType.MODULE_STRUCTURE),
      message = SarifMessage(message),
      locations = locations,
      properties = SarifResultProperties(
        projectPath = projectPath,
        adviceType = SarifAdviceType.MODULE_STRUCTURE,
        moduleAdviceName = advice.name,
      ),
    )
  }

  private fun duplicateClassResult(
    projectPath: String,
    duplicateClass: DuplicateClass,
    severity: SarifSeveritySnapshot,
    locations: List<SarifLocation>,
  ): SarifResult {
    val providers = duplicateClass.dependencies.joinToString { it.gav() }
    return SarifResult(
      ruleId = SarifRules.DUPLICATE_CLASS,
      level = severity.levelFor(SarifAdviceType.DUPLICATE_CLASS),
      message = SarifMessage(
        "${duplicateClass.className} is provided by multiple dependencies on the ${duplicateClass.classpathName} classpath: $providers."
      ),
      locations = locations,
      properties = SarifResultProperties(
        projectPath = projectPath,
        adviceType = SarifAdviceType.DUPLICATE_CLASS,
        className = duplicateClass.className,
      ),
    )
  }

  private fun locationsFor(projectPath: String): List<SarifLocation> {
    val uri = buildFileUris[projectPath]?.takeIf { it.isNotBlank() } ?: return emptyList()
    return listOf(
      SarifLocation(
        physicalLocation = SarifPhysicalLocation(
          artifactLocation = SarifArtifactLocation(uri = uri)
        )
      )
    )
  }
}
