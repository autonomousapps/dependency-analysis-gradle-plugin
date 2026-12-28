// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("HasPlatformType")

package com.autonomousapps.internal

import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider

internal const val ROOT_DIR = "reports/dependency-analysis"

internal class OutputPaths(
  private val project: Project,
  variantName: String
) {

  private fun file(path: String): Provider<RegularFile> = project.layout.buildDirectory.file(path)
  private fun dir(path: String): Provider<Directory> = project.layout.buildDirectory.dir(path)

  private val variantDirectory = "$ROOT_DIR/$variantName"
  private val intermediatesDir = "${variantDirectory}/intermediates"

  val compileArtifactsPath = file("${intermediatesDir}/artifacts.json")
  val runtimeArtifactsPath = file("${intermediatesDir}/artifacts-runtime.json")
  val excludedIdentifiersPath = file("${intermediatesDir}/excluded-identifiers.json")
  val excludedIdentifiersRuntimePath = file("${intermediatesDir}/excluded-identifiers-runtime.json")
  val externalDependenciesCompilePath = file("${intermediatesDir}/external-dependencies-compile.txt")
  val externalDependenciesRuntimePath = file("${intermediatesDir}/external-dependencies-runtime.txt")
  val duplicateCompileClasspathPath = file("${intermediatesDir}/duplicate-classes-compile.json")
  val duplicateCompileRuntimePath = file("${intermediatesDir}/duplicate-classes-runtime.json")
  val explodedJarsPath = file("${intermediatesDir}/exploded-jars.json.gz")
  val binaryClassesPath = file("${intermediatesDir}/binary-classes.json.gz")
  val explodedKlibsPath = file("${intermediatesDir}/exploded-klibs.json")
  val inlineUsagePath = file("${intermediatesDir}/inline-usage.json")
  val typealiasUsagePath = file("${intermediatesDir}/typealias-usage.json")
  val inlineUsageErrorsPath = file("${intermediatesDir}/inline-usage-errors.txt")
  val androidResPath = file("${intermediatesDir}/android-res.json")
  val androidResToResUsagePath = file("${intermediatesDir}/android-res-by-res-usage.json")
  val androidResToResUsageRuntimePath = file("${intermediatesDir}/android-res-by-res-usage-runtime.json")
  val androidAssetSourcePath = file("${intermediatesDir}/exploded-assets.json")
  val manifestPackagesPath = file("${intermediatesDir}/manifest-packages.json")
  val serviceLoaderDependenciesPath = file("${intermediatesDir}/service-loaders.json")
  val nativeDependenciesPath = file("${intermediatesDir}/native-libs.json")
  val androidLintersPath = file("${intermediatesDir}/android-linters.json")
  val androidAssetsPath = file("${intermediatesDir}/android-asset-providers.json")
  val declaredProcPath = file("${intermediatesDir}/procs-declared.json")
  val abiJvmPath = file("${intermediatesDir}/abi.json")
  val abiKlibPath = file("${intermediatesDir}/abi-klib.json")
  val abiDumpPath = file("${variantDirectory}/abi-dump.txt")
  val dependenciesDir = dir("${variantDirectory}/dependencies")
  val explodedSourcePath = file("${intermediatesDir}/exploded-source.json")
  val explodingBytecodePath = file("${intermediatesDir}/exploding-bytecode.json")
  val syntheticProjectPath = file("${intermediatesDir}/synthetic-project.json.gz")
  val dependencyTraceReportPath = file("${variantDirectory}/dependency-trace-report.json")
  val typeUsagePath = file("${variantDirectory}/type-usage.json")
  val androidScorePath = file("${variantDirectory}/android-score.json")

  /*
   * Graph-related tasks
   */

  private val graphDir = "${variantDirectory}/graph"
  val compileGraphPath = file("${graphDir}/graph-compile.json")
  val compileGraphDotPath = file("${graphDir}/graph-compile.gv")
  val compileNodesPath = file("${graphDir}/graph-compile-nodes.json")
  val runtimeGraphPath = file("${graphDir}/graph-runtime.json")
  val runtimeGraphDotPath = file("${graphDir}/graph-runtime.gv")
  val runtimeNodesPath = file("${graphDir}/graph-runtime-nodes.json")
  val compileDominatorConsolePath = file("${graphDir}/graph-dominator.txt")
  val runtimeDominatorConsolePath = file("${graphDir}/graph-dominator-runtime.txt")
  val compileDominatorGraphPath = file("${graphDir}/graph-dominator.gv")
  val runtimeDominatorGraphPath = file("${graphDir}/graph-dominator-runtime.gv")
  val compileDominatorJsonPath = file("${graphDir}/graph-dominator.json")
  val runtimeDominatorJsonPath = file("${graphDir}/graph-dominator-runtime.json")

  val projectGraphDir = dir("$graphDir/project")
}

/**
 * Differs from [OutputPaths] in that this is for project-aggregator tasks that don't have variants.
 */
@Suppress("SameParameterValue")
internal class NoVariantOutputPaths(private val project: Project) {

  private fun file(path: String): Provider<RegularFile> = project.layout.buildDirectory.file(path)
  private fun dir(path: String): Provider<Directory> = project.layout.buildDirectory.dir(path)

  val locationsPath = file("$ROOT_DIR/declarations.json")
  val kmpSourcesPath = file("$ROOT_DIR/kmp-sources.json")
  val kmpCompilationsPath = file("$ROOT_DIR/kmp-compilations.json")
  val kmpSourceGraphPath = file("$ROOT_DIR/kmp-source-graph.json")
  val resolvedDepsPath = file("$ROOT_DIR/resolved-dependencies-report.txt")
  val resolvedAllLibsVersionsTomlPath = file("$ROOT_DIR/resolvedAllLibs.versions.toml")
  val mergedProjectGraphPath = file("$ROOT_DIR/merged-project-graph.json")
  val aggregateTypeUsagePath = file("$ROOT_DIR/type-usage.json")
  val publicTypesPath = file("$ROOT_DIR/public-types.json")

  /*
   * Advice-related tasks.
   */

  val unfilteredAdvicePath = file("$ROOT_DIR/unfiltered-advice.json")
  val bundledTracesPath = file("$ROOT_DIR/bundled-traces.json")
  val dependencyUsagesPath = file("$ROOT_DIR/usages-dependencies.json")
  val annotationProcessorUsagesPath = file("$ROOT_DIR/usages-annotation-processors.json")
  val filteredAdvicePath = file("$ROOT_DIR/final-advice.json")
  val consoleReportPath = file("$ROOT_DIR/project-health-report.txt")
  val projectMetadataPath = file("$ROOT_DIR/project-metadata.json")
}

/**
 * This is for the holistic, root-level aggregate reports.
 */
internal class RootOutputPaths(private val project: Project) {

  private fun file(path: String): Provider<RegularFile> = project.layout.buildDirectory.file(path)
  private fun dir(path: String): Provider<Directory> = project.layout.buildDirectory.dir(path)

  val duplicateDependenciesPath = file("$ROOT_DIR/duplicate-dependencies-report.json")
  val duplicateDependenciesConsolePath = file("$ROOT_DIR/duplicate-dependencies-report.txt")
  val buildHealthPath = file("$ROOT_DIR/build-health-report.json")
  val consoleReportPath = file("$ROOT_DIR/build-health-report.txt")
  val allLibsVersionsTomlPath = file("$ROOT_DIR/allLibs.versions.toml")
  val shouldFailPath = file("$ROOT_DIR/should-fail.txt")

  val publicTypeUsagePath = file("$ROOT_DIR/public-type-usage-report.json")
  val publicTypeUsageConsolePath = file("$ROOT_DIR/public-type-usage-report.txt")
  val workPlanDir = dir("$ROOT_DIR/work-plan")
}

internal class RedundantSubPluginOutputPaths(private val project: Project) {

  @Suppress("SameParameterValue")
  private fun file(path: String): Provider<RegularFile> = project.layout.buildDirectory.file(path)

  /**
   * This path doesn't use variants because the task that uses it only ever has one instance
   * registered.
   */
  val pluginJvmAdvicePath = file("$ROOT_DIR/advice-plugin-jvm.json")
}

// TODO used by tests
public fun getAdvicePathV2(): String = "$ROOT_DIR/final-advice.json"
public fun getAggregateAdvicePathV2(): String = "$ROOT_DIR/final-advice.json"
public fun getFinalAdvicePathV2(): String = "$ROOT_DIR/build-health-report.json"
public fun getExplodedJarsPathV2(variantName: String): String = "$ROOT_DIR/$variantName/intermediates/exploded-jars.json.gz"
public fun getDuplicateDependenciesReport(): String = "$ROOT_DIR/duplicate-dependencies-report.json"
public fun getDuplicateDependenciesConsoleReport(): String = "$ROOT_DIR/duplicate-dependencies-report.txt"
public fun getAllLibsVersionsTomlPath(): String = "$ROOT_DIR/allLibs.versions.toml"
public fun getResolvedDependenciesReport(): String = "$ROOT_DIR/resolved-dependencies-report.txt"
public fun getResolvedVersionsTomlPath(): String = "$ROOT_DIR/resolvedAllLibs.versions.toml"
public fun getTypeUsagePath(variantName: String = "main"): String = "$ROOT_DIR/$variantName/type-usage.json"
public fun getPublicTypeUsagePath(): String = "$ROOT_DIR/public-type-usage-report.json"
public fun getGraphCompilePath(variantName: String): String = "reports/dependency-analysis/$variantName/graph/graph-compile.json"
