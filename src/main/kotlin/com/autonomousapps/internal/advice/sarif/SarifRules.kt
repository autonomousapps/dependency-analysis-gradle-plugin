// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.advice.sarif

/** Stable SARIF rule identifiers for each advice category. */
internal object SarifRules {
  const val TOOL_NAME = "dependency-analysis-gradle-plugin"
  const val INFORMATION_URI = "https://github.com/autonomousapps/dependency-analysis-gradle-plugin"
  const val HELP_URI = "https://github.com/autonomousapps/dependency-analysis-gradle-plugin/wiki"

  const val UNUSED_DEPENDENCY = "DAGP-UnusedDependency"
  const val USED_TRANSITIVE_DEPENDENCY = "DAGP-UsedTransitiveDependency"
  const val INCORRECT_CONFIGURATION = "DAGP-IncorrectConfiguration"
  const val COMPILE_ONLY = "DAGP-CompileOnly"
  const val RUNTIME_ONLY = "DAGP-RuntimeOnly"
  const val UNUSED_ANNOTATION_PROCESSOR = "DAGP-UnusedAnnotationProcessor"
  const val REDUNDANT_PLUGIN = "DAGP-RedundantPlugin"
  const val MODULE_STRUCTURE = "DAGP-ModuleStructure"
  const val DUPLICATE_CLASS = "DAGP-DuplicateClass"

  val all: List<SarifReportingDescriptor> = listOf(
    descriptor(
      id = UNUSED_DEPENDENCY,
      name = "UnusedDependency",
      shortDescription = "Unused dependency should be removed",
      fullDescription = "A declared dependency is unused and should be removed from the build script.",
    ),
    descriptor(
      id = USED_TRANSITIVE_DEPENDENCY,
      name = "UsedTransitiveDependency",
      shortDescription = "Used transitive dependency should be declared directly",
      fullDescription = "A dependency is used by this module but is only available transitively and should be declared directly.",
    ),
    descriptor(
      id = INCORRECT_CONFIGURATION,
      name = "IncorrectConfiguration",
      shortDescription = "Dependency is declared on the wrong configuration",
      fullDescription = "A dependency is used but declared on a configuration that does not match its usage.",
    ),
    descriptor(
      id = COMPILE_ONLY,
      name = "CompileOnly",
      shortDescription = "Dependency could be compileOnly",
      fullDescription = "A dependency is only needed at compile time and could be declared as compileOnly.",
    ),
    descriptor(
      id = RUNTIME_ONLY,
      name = "RuntimeOnly",
      shortDescription = "Dependency could be runtimeOnly",
      fullDescription = "A dependency is only needed at runtime and could be declared as runtimeOnly.",
    ),
    descriptor(
      id = UNUSED_ANNOTATION_PROCESSOR,
      name = "UnusedAnnotationProcessor",
      shortDescription = "Unused annotation processor should be removed",
      fullDescription = "An annotation processor is declared but unused and should be removed.",
    ),
    descriptor(
      id = REDUNDANT_PLUGIN,
      name = "RedundantPlugin",
      shortDescription = "Redundant plugin should be removed",
      fullDescription = "A plugin is applied but redundant and can be removed.",
    ),
    descriptor(
      id = MODULE_STRUCTURE,
      name = "ModuleStructure",
      shortDescription = "Module structure can be simplified",
      fullDescription = "This module's structure can be simplified, for example by converting an Android module to JVM.",
    ),
    descriptor(
      id = DUPLICATE_CLASS,
      name = "DuplicateClass",
      shortDescription = "Duplicate class on the classpath",
      fullDescription = "The same class is provided by multiple dependencies, so runtime behavior can depend on classpath order.",
    ),
  )

  private fun descriptor(
    id: String,
    name: String,
    shortDescription: String,
    fullDescription: String,
  ) = SarifReportingDescriptor(
    id = id,
    name = name,
    shortDescription = SarifMessage(shortDescription),
    fullDescription = SarifMessage(fullDescription),
    helpUri = HELP_URI,
    defaultConfiguration = SarifReportingConfiguration(level = SarifLevel.WARNING),
  )
}

internal object SarifLevel {
  const val ERROR = "error"
  const val WARNING = "warning"
  const val NOTE = "note"
}

internal object SarifAdviceType {
  const val UNUSED = "unused"
  const val USED_TRANSITIVE = "usedTransitive"
  const val INCORRECT_CONFIGURATION = "incorrectConfiguration"
  const val COMPILE_ONLY = "compileOnly"
  const val RUNTIME_ONLY = "runtimeOnly"
  const val ANNOTATION_PROCESSOR = "annotationProcessor"
  const val REDUNDANT_PLUGIN = "redundantPlugin"
  const val MODULE_STRUCTURE = "moduleStructure"
  const val DUPLICATE_CLASS = "duplicateClass"
}
