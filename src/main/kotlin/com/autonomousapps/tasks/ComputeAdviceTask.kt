// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.tasks

import com.autonomousapps.extension.DependenciesHandler
import com.autonomousapps.internal.Bundles
import com.autonomousapps.internal.UsageContainer
import com.autonomousapps.internal.android.ProductFlavor
import com.autonomousapps.internal.transform.TransformFactory
import com.autonomousapps.internal.utils.*
import com.autonomousapps.model.*
import com.autonomousapps.model.internal.DependencyGraphView
import com.autonomousapps.model.internal.ProjectType
import com.autonomousapps.model.internal.declaration.Bucket
import com.autonomousapps.model.internal.declaration.ConfigurationNames
import com.autonomousapps.model.internal.declaration.Declaration
import com.autonomousapps.model.internal.intermediates.*
import com.autonomousapps.model.internal.kmp.KmpCompilation
import com.autonomousapps.model.internal.kmp.SourceGraph
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.*
import org.gradle.workers.WorkAction
import org.gradle.workers.WorkParameters
import org.gradle.workers.WorkerExecutor
import javax.inject.Inject

/**
 * Takes [usage][com.autonomousapps.model.internal.intermediates.Usage] information from [ComputeUsagesTask] and emits
 * the set of transforms a user should perform to have correct and simple dependency declarations. I.e., produces the
 * advice.
 */
@CacheableTask
public abstract class ComputeAdviceTask @Inject constructor(
  private val workerExecutor: WorkerExecutor,
) : DefaultTask() {

  init {
    description = "Merges dependency usage reports from variant-specific computations"
  }

  @get:Input
  public abstract val projectPath: Property<String>

  @get:Input
  public abstract val buildPath: Property<String>

  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFiles
  public abstract val dependencyUsageReports: ListProperty<RegularFile>

  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFiles
  public abstract val dependencyGraphViews: ListProperty<RegularFile>

  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFiles
  public abstract val androidScoreReports: ListProperty<RegularFile>

  @get:PathSensitive(PathSensitivity.NONE)
  @get:InputFile
  public abstract val declarations: RegularFileProperty

  // TODO(tsr): stop using @Nested
  @get:Nested
  public abstract val bundles: Property<DependenciesHandler.SerializableBundles>

  @get:Input
  public abstract val autoBundleMavenGroups: Property<Boolean>

  @get:Input
  public abstract val supportedSourceSets: SetProperty<String>

  @get:Input
  public abstract val explicitSourceSets: SetProperty<String>

  @get:Input
  public abstract val ignoreKtx: Property<Boolean>

  @get:Input
  public abstract val projectType: Property<ProjectType>

  @get:Input
  public abstract val kapt: Property<Boolean>

  @get:Input
  public abstract val legacyKapt: Property<Boolean>

  @get:Input
  public abstract val buildTypes: SetProperty<String>

  @get:Input
  public abstract val productFlavors: SetProperty<ProductFlavor>

  @get:Optional
  @get:PathSensitive(PathSensitivity.NONE)
  @get:InputFile
  public abstract val redundantJvmPluginReport: RegularFileProperty

  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFiles
  public abstract val duplicateClassesReports: ListProperty<RegularFile>

  /** Only available in KMP projects. */
  @get:Optional
  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFile
  public abstract val kmpSourceGraph: RegularFileProperty

  /** Only available in KMP projects. */
  @get:Optional
  @get:PathSensitive(PathSensitivity.RELATIVE)
  @get:InputFile
  public abstract val kmpCompilations: RegularFileProperty

  /*
   * Outputs.
   */

  @get:OutputFile
  public abstract val output: RegularFileProperty

  @get:OutputFile
  public abstract val dependencyUsages: RegularFileProperty

  @get:OutputFile
  public abstract val annotationProcessorUsages: RegularFileProperty

  @get:OutputFile
  public abstract val bundledTraces: RegularFileProperty

  @TaskAction public fun action() {
    workerExecutor.noIsolation().submit(ComputeAdviceAction::class.java) {
      it.projectPath.set(projectPath)
      it.buildPath.set(buildPath)
      it.dependencyUsageReports.set(dependencyUsageReports)
      it.dependencyGraphViews.set(dependencyGraphViews)
      it.androidScoreReports.set(androidScoreReports)
      it.declarations.set(declarations)
      it.bundles.set(bundles)
      it.autoBundleMavenGroups.set(autoBundleMavenGroups)
      it.supportedSourceSets.set(supportedSourceSets)
      it.explicitSourceSets.set(explicitSourceSets)
      it.buildTypes.set(buildTypes)
      it.productFlavors.set(productFlavors)
      it.ignoreKtx.set(ignoreKtx)
      it.projectType.set(projectType)
      it.kapt.set(kapt)
      it.legacyKapt.set(legacyKapt)
      it.redundantPluginReport.set(redundantJvmPluginReport)
      it.duplicateClassesReports.set(duplicateClassesReports)
      it.kmpSourceGraph.set(kmpSourceGraph)
      it.kmpCompilations.set(kmpCompilations)

      it.output.set(output)
      it.dependencyUsages.set(dependencyUsages)
      it.annotationProcessorUsages.set(annotationProcessorUsages)
      it.bundledTraces.set(bundledTraces)
    }
  }

  public interface ComputeAdviceParameters : WorkParameters {
    public val projectPath: Property<String>
    public val buildPath: Property<String>
    public val dependencyUsageReports: ListProperty<RegularFile>
    public val dependencyGraphViews: ListProperty<RegularFile>
    public val androidScoreReports: ListProperty<RegularFile>
    public val declarations: RegularFileProperty
    public val bundles: Property<DependenciesHandler.SerializableBundles>
    public val autoBundleMavenGroups: Property<Boolean>
    public val supportedSourceSets: SetProperty<String>
    public val explicitSourceSets: SetProperty<String>
    public val buildTypes: SetProperty<String>
    public val productFlavors: SetProperty<ProductFlavor>
    public val ignoreKtx: Property<Boolean>
    public val projectType: Property<ProjectType>
    public val kapt: Property<Boolean>
    public val legacyKapt: Property<Boolean>
    public val redundantPluginReport: RegularFileProperty
    public val duplicateClassesReports: ListProperty<RegularFile>
    public val kmpSourceGraph: RegularFileProperty
    public val kmpCompilations: RegularFileProperty

    public val output: RegularFileProperty
    public val dependencyUsages: RegularFileProperty
    public val annotationProcessorUsages: RegularFileProperty
    public val bundledTraces: RegularFileProperty
  }

  public abstract class ComputeAdviceAction : WorkAction<ComputeAdviceParameters> {

    override fun execute() {
      val output = parameters.output.getAndDelete()
      val dependencyUsagesOut = parameters.dependencyUsages.getAndDelete()
      val annotationProcessorUsagesOut = parameters.annotationProcessorUsages.getAndDelete()
      val bundleTraces = parameters.bundledTraces.getAndDelete()

      val projectPath = parameters.projectPath.get()
      val buildPath = parameters.buildPath.get()
      val declarations = parameters.declarations.fromJsonSet<Declaration>().toSortedSet()
      val dependencyGraph = DependencyGraphView.asMap(parameters.dependencyGraphViews)
      val androidScore = parameters.androidScoreReports.get()
        .map { it.fromJson<AndroidScoreVariant>() }
        .run { AndroidScore.ofVariants(this) }
        .toSetOrEmpty()
      val bundleRules = parameters.bundles.get()
      val autoBundleMavenGroups = parameters.autoBundleMavenGroups.get()
      val traces = parameters.dependencyUsageReports.get().flatMapToOrderedSet { it.fromJsonSet<DependencyTraceReport>() }
      val usageBuilder = UsageBuilder(
        traces = traces,
        // TODO(tsr): it would be clearer to get this from a SyntheticProject
        // TODO(tsr): this now includes the runtime graph. Maybe strip it if it's problematic here
        sourceKinds = dependencyGraph.values.map { it.sourceKind },
      )
      val dependencyUsages = usageBuilder.dependencyUsages
      val annotationProcessorUsages = usageBuilder.annotationProcessingUsages
      val supportedSourceSets = parameters.supportedSourceSets.get()
      val explicitSourceSets = parameters.explicitSourceSets.get()
      val projectType = parameters.projectType.get()
      val isKaptApplied = parameters.kapt.get()
      val isLegacyKaptApplied = parameters.legacyKapt.get()
      val ignoreKtx = parameters.ignoreKtx.get()
      val configurationNames = ConfigurationNames(
        projectType = projectType,
        supportedSourceSetNames = supportedSourceSets,
        buildTypes = parameters.buildTypes.get(),
        productFlavors = parameters.productFlavors.get(),
      )
      val kmpSourceGraph = parameters.kmpSourceGraph.orNull?.fromJson<SourceGraph>()
      val kmpCompilations = parameters.kmpCompilations.fromNullableJsonSet<KmpCompilation>()

      val bundles = Bundles.of(
        projectPath = projectPath,
        dependencyGraph = dependencyGraph,
        bundleRules = bundleRules,
        autoBundleMavenGroups = autoBundleMavenGroups,
        dependencyUsages = dependencyUsages,
        declarations = declarations,
        configurationNames = configurationNames,
        ignoreKtx = ignoreKtx,
      )

      val dependencyAdviceBuilder = DependencyAdviceBuilder(
        projectPath = projectPath,
        buildPath = buildPath,
        bundles = bundles,
        dependencyUsages = dependencyUsages,
        annotationProcessorUsages = annotationProcessorUsages,
        declarations = declarations,
        dependencyGraph = dependencyGraph,
        explicitSourceSets = explicitSourceSets,
        projectType = projectType,
        configurationNames = configurationNames,
        kmpSourceGraph = kmpSourceGraph,
        kmpCompilations = kmpCompilations,
        isKaptApplied = isKaptApplied,
      )

      val pluginAdviceBuilder = PluginAdviceBuilder(
        isKaptApplied = isKaptApplied,
        isLegacyKaptApplied = isLegacyKaptApplied,
        redundantPlugins = parameters.redundantPluginReport.fromNullableJsonSet<PluginAdvice>(),
        annotationProcessorUsages = annotationProcessorUsages,
      )

      val projectAdvice = ProjectAdvice(
        projectPath = projectPath,
        dependencyAdvice = dependencyAdviceBuilder.advice,
        pluginAdvice = pluginAdviceBuilder.getPluginAdvice(),
        moduleAdvice = androidScore,
        warning = buildWarning(),
      )

      output.bufferWriteJson(projectAdvice)
      dependencyUsagesOut.bufferWriteJson(UsageContainer.of(dependencyUsages))
      annotationProcessorUsagesOut.bufferWriteJson(UsageContainer.of(annotationProcessorUsages))
      bundleTraces.bufferWriteJsonSet(dependencyAdviceBuilder.bundledTraces)
    }

    private fun buildWarning(): Warning {
      val duplicateClassesReports = parameters.duplicateClassesReports.get().asSequence()
        .flatMap { it.fromJsonSet<DuplicateClass>() }
        .toSortedSet()

      return Warning(duplicateClassesReports)
    }
  }
}

internal class PluginAdviceBuilder(
  isKaptApplied: Boolean,
  isLegacyKaptApplied: Boolean,
  redundantPlugins: Set<PluginAdvice>,
  annotationProcessorUsages: Map<Coordinates, Set<Usage>>,
) {

  private val pluginAdvice = mutableSetOf<PluginAdvice>()

  fun getPluginAdvice(): Set<PluginAdvice> = pluginAdvice

  init {
    pluginAdvice.addAll(redundantPlugins)

    if (isKaptApplied) {
      val usedProcs = annotationProcessorUsages.asSequence()
        .filter { (_, usages) -> usages.any { it.bucket == Bucket.ANNOTATION_PROCESSOR } }
        .map { it.key }
        .toSet()

      // kapt is unused
      if (usedProcs.isEmpty()) {
        pluginAdvice.add(PluginAdvice.redundantKapt())
      }
    } else if (isLegacyKaptApplied) {
      val usedProcs = annotationProcessorUsages.asSequence()
        .filter { (_, usages) -> usages.any { it.bucket == Bucket.ANNOTATION_PROCESSOR } }
        .map { it.key }
        .toSet()

      // kapt is unused
      if (usedProcs.isEmpty()) {
        pluginAdvice.add(PluginAdvice.redundantLegacyKapt())
      }
    }
  }
}

internal class DependencyAdviceBuilder(
  private val projectPath: String,
  private val buildPath: String,
  private val bundles: Bundles,
  private val dependencyUsages: Map<Coordinates, Set<Usage>>,
  private val annotationProcessorUsages: Map<Coordinates, Set<Usage>>,
  private val declarations: Set<Declaration>,
  private val dependencyGraph: Map<String, DependencyGraphView>,
  private val explicitSourceSets: Set<String>,
  private val projectType: ProjectType,
  private val configurationNames: ConfigurationNames,
  private val kmpSourceGraph: SourceGraph?,
  private val kmpCompilations: Set<KmpCompilation>?,
  private val isKaptApplied: Boolean,
) {

  /** The unfiltered advice. */
  val advice: Set<Advice>

  /** Dependencies that are removed from [advice] because they match a bundle rule. Used by **Reason**. */
  val bundledTraces: MutableSet<BundleTrace> = sortedSetOf()

  init {
    advice = computeDependencyAdvice()
      .plus(computeAnnotationProcessorAdvice())
      .toSortedSet()
  }

  private fun computeDependencyAdvice(): Sequence<Advice> {
    val declarations = declarations
      .filterToOrderedSet { configurationNames.isForRegularDependency(it.configurationName) }

    fun Advice.isRemoveTestDependencyOnSelf(): Boolean {
      return coordinates.identifier == projectPath
        // https://github.com/gradle/gradle/blob/d9303339298e6206182fd1f5c7e51f11e4bdff30/subprojects/plugins/src/main/java/org/gradle/api/plugins/JavaTestFixturesPlugin.java#L68
        && (fromConfiguration?.equals("testFixturesApi") == true
        // https://github.com/gradle/gradle/blob/d9303339298e6206182fd1f5c7e51f11e4bdff30/subprojects/plugins/src/main/java/org/gradle/api/plugins/JavaTestFixturesPlugin.java#L70
        || fromConfiguration?.lowercase()?.endsWith("testimplementation") == true)
    }

    fun Advice.isAddTestDependencyOnSelf(): Boolean {
      // Must be this project
      if (coordinates.identifier != projectPath) return false
      // Must be add-advice
      if (fromConfiguration != null || toConfiguration == null) return false

      // Handle testImplementation, commonTestImplementation, jvmTestImplementation, etc.
      return toConfiguration.endsWith("testimplementation", ignoreCase = true)
    }

    val originalAdvicePairs = dependencyUsages
      .flatMap { (coordinates, usages) ->
        newTransform(
          coordinates = coordinates,
          declarations = declarations,
          dependencyGraph = dependencyGraph,
        )
          .reduce(usages)
          .map { advice -> advice to coordinates }
      }

    val originalAdvice = originalAdvicePairs.mapToOrderedSet { it.first }

    return originalAdvicePairs.asSequence()
      // "null" removes the advice
      .mapNotNull { (advice, originalCoordinates) ->
        // Make sure to do all operations here based on the originalCoordinates used in the graph.
        // The 'advice.coordinates' may be reduced - e.g. contain fewer capabilities in the GradleVariantIdentifier.
        when {
          // The user cannot change these
          advice.isRemoveTestDependencyOnSelf() -> null

          // The user should not have to add a test dependency on self
          advice.isAddTestDependencyOnSelf() -> null

          // TODO(tsr): Update bundledTraces and Reason? The current output is OK, but lacks specificity in the non-null
          //  `parentAdvice` case.
          // This can transform add-advice to change-advice. Currently only for KMP projects where the "parent" KMP dep
          // is declared on a commonX configuration, and the "child" -jvm or -android dep needs to be upgraded.
          advice.isAdd() && bundles.hasParent(originalCoordinates) -> {
            val parent = bundles.findParent(originalCoordinates)!!

            val parentAdvice = bundles.maybeParent(advice, originalCoordinates)
            if (parentAdvice != advice) {
              bundledTraces.add(BundleTrace.DeclaredParent(parent = parent, child = originalCoordinates))
              parentAdvice
            } else {
              null
            }
          }

          // If the user has opted into bundle groups, strip advice that would add a transitive dep for a group that's
          // been declared.
          advice.isAdd() && bundles.isAutoGroup(originalCoordinates, originalAdvice) -> null

          // Optionally map given advice to "primary" advice, if bundle has a primary
          advice.isAdd() -> {
            val p = bundles.maybePrimary(advice, originalCoordinates)
            if (p != advice) {
              bundledTraces.add(BundleTrace.PrimaryMap(primary = p.coordinates, subordinate = originalCoordinates))
            }
            p
          }

          advice.isRemove() && bundles.hasUsedChild(originalCoordinates) -> {
            val child = bundles.findUsedChild(originalCoordinates)!!
            bundledTraces.add(BundleTrace.UsedChild(parent = originalCoordinates, child = child))
            null
          }

          // If the advice has a used child, don't change it
          advice.isAnyChange() && bundles.hasUsedChild(originalCoordinates) -> {
            val child = bundles.findUsedChild(originalCoordinates)!!
            bundledTraces.add(BundleTrace.UsedChild(parent = originalCoordinates, child = child))
            null
          }

          // TODO(tsr): delete this once fully confident it's not needed. All the tests now pass without it.
          //  remember to delete the unit tests too.
          // For KMP projects, if the advice is to move the dependency from a commonX source set to a specific target,
          // ignore it for now. If the advice is to move and upgrade, then just upgrade but keep in the same source set.
          //projectType == ProjectType.KMP && advice.isAnyChange() -> {
          //  KmpCommonDependencies.ensureUnbroken(advice)
          //}

          else -> advice
        }
      }
  }

  // nb: no bundle support for annotation processors
  private fun computeAnnotationProcessorAdvice(): Sequence<Advice> {
    val declarations = declarations
      .filterToOrderedSet { configurationNames.isForAnnotationProcessor(it.configurationName) }

    return annotationProcessorUsages.asSequence()
      .flatMap { (coordinates, usages) ->
        newTransform(
          coordinates = coordinates,
          declarations = declarations,
          dependencyGraph = emptyMap(),
        ).reduce(usages)
      }
  }

  private fun newTransform(
    coordinates: Coordinates,
    declarations: Set<Declaration>,
    dependencyGraph: Map<String, DependencyGraphView>,
  ): Usage.Transform {
    return TransformFactory(
      coordinates = coordinates,
      declarations = declarations,
      dependencyGraph = dependencyGraph,
      buildPath = buildPath,
      configurationNames = configurationNames,
      explicitSourceSets = explicitSourceSets,
      kmpSourceGraph = kmpSourceGraph,
      kmpCompilation = kmpCompilations,
      isKaptApplied = isKaptApplied,
    ).of(projectType)
  }
}
