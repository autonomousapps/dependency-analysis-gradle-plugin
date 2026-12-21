// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.advice.sarif

import com.autonomousapps.internal.utils.fromJson
import com.autonomousapps.internal.utils.toJson
import com.autonomousapps.model.Advice
import com.autonomousapps.model.AndroidScore
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.DuplicateClass
import com.autonomousapps.model.GradleVariantIdentification
import com.autonomousapps.model.ModuleCoordinates
import com.autonomousapps.model.PluginAdvice
import com.autonomousapps.model.ProjectAdvice
import com.autonomousapps.model.Warning
import com.autonomousapps.model.source.JvmSourceKind
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

internal class SarifReportBuilderTest {

  private val gvi = GradleVariantIdentification.EMPTY

  @Test fun `empty advice produces a valid SARIF document with no results`() {
    val report = SarifReportBuilder(
      projectAdvice = listOf(ProjectAdvice(":lib")),
      toolVersion = "test",
    ).build()

    assertThat(report.version).isEqualTo("2.1.0")
    assertThat(report.schema).contains("sarif-schema-2.1.0.json")
    assertThat(report.runs).hasSize(1)
    assertThat(report.runs.single().tool.driver.name).isEqualTo(SarifRules.TOOL_NAME)
    assertThat(report.runs.single().tool.driver.informationUri).isEqualTo(SarifRules.INFORMATION_URI)
    assertThat(report.runs.single().tool.driver.rules.map { it.id }).containsExactlyElementsIn(
      SarifRules.all.map { it.id }
    )
    assertThat(report.runs.single().results).isEmpty()

    val json = report.toJson()
    assertThat(json).contains("\"version\":\"2.1.0\"")
    assertThat(json).contains("\"\$schema\"")
    assertThat(json).contains("\"rules\"")
    SarifRules.all.forEach { rule ->
      assertThat(json).contains("\"id\":\"${rule.id}\"")
    }
    val parsed = json.fromJson<SarifReport>()
    assertThat(parsed.runs.single().results).isEmpty()
  }

  @Test fun `maps each advice category to a stable ruleId and structured properties`() {
    val unused = Advice.ofRemove(module("com.example:unused"), "implementation")
    val usedTransitive = Advice.ofAdd(module("com.example:transitive"), "implementation")
    val incorrect = Advice.ofChange(Coordinates.of(":api-lib"), "implementation", "api")
    val compileOnly = Advice.ofChange(module("com.example:annotations"), "implementation", "compileOnly")
    val runtimeOnly = Advice.ofChange(module("com.example:runtime"), "implementation", "runtimeOnly")
    val processor = Advice.ofRemove(module("com.example:processor"), "annotationProcessor")

    val projectAdvice = ProjectAdvice(
      projectPath = ":app",
      dependencyAdvice = setOf(unused, usedTransitive, incorrect, compileOnly, runtimeOnly, processor),
      pluginAdvice = setOf(PluginAdvice.redundantJavaLibrary()),
      moduleAdvice = setOf(
        AndroidScore(
          hasAndroidAssets = false,
          hasAndroidRes = false,
          usesAndroidClasses = false,
          hasBuildConfig = false,
          hasAndroidDependencies = false,
          hasBuildTypeSourceSplits = false,
        )
      ),
      warning = Warning(
        setOf(
          DuplicateClass(
            sourceKind = JvmSourceKind.of("main"),
            classpathName = DuplicateClass.COMPILE_CLASSPATH_NAME,
            className = "com/example/Dup",
            dependencies = setOf(module("com.example:a"), module("com.example:b")),
          )
        )
      ),
    )

    val report = SarifReportBuilder(
      projectAdvice = listOf(projectAdvice),
      buildFileUris = mapOf(":app" to "app/build.gradle.kts"),
      toolVersion = "test",
    ).build()

    val results = report.runs.single().results
    assertThat(results.map { it.ruleId }).containsExactly(
      SarifRules.UNUSED_DEPENDENCY,
      SarifRules.USED_TRANSITIVE_DEPENDENCY,
      SarifRules.INCORRECT_CONFIGURATION,
      SarifRules.COMPILE_ONLY,
      SarifRules.RUNTIME_ONLY,
      SarifRules.UNUSED_ANNOTATION_PROCESSOR,
      SarifRules.REDUNDANT_PLUGIN,
      SarifRules.MODULE_STRUCTURE,
      SarifRules.DUPLICATE_CLASS,
    )

    val unusedResult = results.single { it.ruleId == SarifRules.UNUSED_DEPENDENCY }
    assertThat(unusedResult.level).isEqualTo(SarifLevel.WARNING)
    assertThat(unusedResult.message.text).contains("Remove unused dependency")
    assertThat(unusedResult.locations.single().physicalLocation.artifactLocation.uri)
      .isEqualTo("app/build.gradle.kts")
    assertThat(unusedResult.properties.projectPath).isEqualTo(":app")
    assertThat(unusedResult.properties.adviceType).isEqualTo(SarifAdviceType.UNUSED)
    assertThat(unusedResult.properties.dependencyCoordinates).isEqualTo("com.example:unused:1.0")
    assertThat(unusedResult.properties.fromConfiguration).isEqualTo("implementation")
    assertThat(unusedResult.properties.toConfiguration).isNull()

    val changeResult = results.single { it.ruleId == SarifRules.INCORRECT_CONFIGURATION }
    assertThat(changeResult.properties.fromConfiguration).isEqualTo("implementation")
    assertThat(changeResult.properties.toConfiguration).isEqualTo("api")
    assertThat(changeResult.properties.dependencyCoordinates).isEqualTo(":api-lib")
  }

  @Test fun `aligns result level with configured fail severity`() {
    val projectAdvice = ProjectAdvice(
      projectPath = ":lib",
      dependencyAdvice = setOf(Advice.ofRemove(module("com.example:unused"), "api")),
    )

    val report = SarifReportBuilder(
      projectAdvice = listOf(projectAdvice),
      severityByProject = mapOf(":lib" to SarifSeveritySnapshot(unusedFail = true)),
      toolVersion = "test",
    ).build()

    assertThat(report.runs.single().results.single().level).isEqualTo(SarifLevel.ERROR)
  }

  @Test fun `aggregates results from multiple projects and omits unknown locations`() {
    val libAdvice = ProjectAdvice(
      projectPath = ":lib",
      dependencyAdvice = setOf(Advice.ofRemove(module("com.example:unused"), "implementation")),
    )
    val appAdvice = ProjectAdvice(
      projectPath = ":app",
      dependencyAdvice = setOf(Advice.ofAdd(module("com.example:needed"), "implementation")),
    )

    val report = SarifReportBuilder(
      projectAdvice = listOf(libAdvice, appAdvice),
      buildFileUris = mapOf(":app" to "app/build.gradle"),
      toolVersion = "test",
    ).build()

    val results = report.runs.single().results
    assertThat(results).hasSize(2)
    assertThat(results.map { it.properties.projectPath }).containsExactly(":app", ":lib")

    val appResult = results.single { it.properties.projectPath == ":app" }
    assertThat(appResult.locations.single().physicalLocation.artifactLocation.uri).isEqualTo("app/build.gradle")

    val libResult = results.single { it.properties.projectPath == ":lib" }
    assertThat(libResult.locations).isEmpty()
  }

  private fun module(identifier: String) = ModuleCoordinates(identifier, "1.0", gvi)
}
