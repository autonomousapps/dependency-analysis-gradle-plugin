// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.advice.sarif

import com.autonomousapps.extension.Behavior
import com.autonomousapps.extension.Fail
import com.squareup.moshi.JsonClass

/**
 * Per-project snapshot of whether each advice category is configured to fail the build.
 *
 * Used as a task input so SARIF `level` can follow `issues { ... severity("fail"|"warn") }`.
 */
@JsonClass(generateAdapter = false)
internal data class SarifSeveritySnapshot(
  val unusedFail: Boolean = false,
  val usedTransitiveFail: Boolean = false,
  val incorrectConfigurationFail: Boolean = false,
  val compileOnlyFail: Boolean = false,
  val runtimeOnlyFail: Boolean = false,
  val annotationProcessorFail: Boolean = false,
  val redundantPluginFail: Boolean = false,
  val moduleStructureFail: Boolean = false,
  val duplicateClassFail: Boolean = false,
) {
  fun levelFor(adviceType: String): String {
    val fail = when (adviceType) {
      SarifAdviceType.UNUSED -> unusedFail
      SarifAdviceType.USED_TRANSITIVE -> usedTransitiveFail
      SarifAdviceType.INCORRECT_CONFIGURATION -> incorrectConfigurationFail
      SarifAdviceType.COMPILE_ONLY -> compileOnlyFail
      SarifAdviceType.RUNTIME_ONLY -> runtimeOnlyFail
      SarifAdviceType.ANNOTATION_PROCESSOR -> annotationProcessorFail
      SarifAdviceType.REDUNDANT_PLUGIN -> redundantPluginFail
      SarifAdviceType.MODULE_STRUCTURE -> moduleStructureFail
      SarifAdviceType.DUPLICATE_CLASS -> duplicateClassFail
      else -> false
    }
    return if (fail) SarifLevel.ERROR else SarifLevel.WARNING
  }

  companion object {
    fun from(
      anyBehavior: List<Behavior>,
      unusedDependenciesBehavior: List<Behavior>,
      usedTransitiveDependenciesBehavior: List<Behavior>,
      incorrectConfigurationBehavior: List<Behavior>,
      compileOnlyBehavior: List<Behavior>,
      runtimeOnlyBehavior: List<Behavior>,
      unusedProcsBehavior: List<Behavior>,
      duplicateClassWarningsBehavior: List<Behavior>,
      redundantPluginsBehavior: Behavior,
      moduleStructureBehavior: Behavior,
    ): SarifSeveritySnapshot {
      val anyFail = anyBehavior.any { it is Fail }
      return SarifSeveritySnapshot(
        unusedFail = anyFail || unusedDependenciesBehavior.any { it is Fail },
        usedTransitiveFail = anyFail || usedTransitiveDependenciesBehavior.any { it is Fail },
        incorrectConfigurationFail = anyFail || incorrectConfigurationBehavior.any { it is Fail },
        compileOnlyFail = anyFail || compileOnlyBehavior.any { it is Fail },
        runtimeOnlyFail = anyFail || runtimeOnlyBehavior.any { it is Fail },
        annotationProcessorFail = anyFail || unusedProcsBehavior.any { it is Fail },
        redundantPluginFail = anyFail || redundantPluginsBehavior is Fail,
        moduleStructureFail = anyFail || moduleStructureBehavior is Fail,
        duplicateClassFail = anyFail || duplicateClassWarningsBehavior.any { it is Fail },
      )
    }
  }
}
