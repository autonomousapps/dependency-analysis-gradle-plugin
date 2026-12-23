// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.transform

import com.autonomousapps.graph.Graphs.lowestCommonAncestorOrNull
import com.autonomousapps.internal.DependencyScope
import com.autonomousapps.internal.transform.KmpTransform.SourceSetAndConfiguration.Companion.sourceSetNames
import com.autonomousapps.internal.utils.*
import com.autonomousapps.model.Advice
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.internal.DependencyGraphView
import com.autonomousapps.model.internal.declaration.Bucket
import com.autonomousapps.model.internal.declaration.ConfigurationNames
import com.autonomousapps.model.internal.declaration.Declaration
import com.autonomousapps.model.internal.intermediates.Reason
import com.autonomousapps.model.internal.intermediates.Usage
import com.autonomousapps.model.internal.kmp.SourceGraph
import com.autonomousapps.model.source.KmpSourceKind
import com.autonomousapps.model.source.SourceKind

internal class KmpTransform(
  private val kmpSourceGraph: SourceGraph,
  coordinates: Coordinates,
  declarations: Set<Declaration>,
  explicitSourceSets: Set<String>,
  configurationNames: ConfigurationNames,
  buildPath: String,
  dependencyGraph: Map<String, DependencyGraphView>,
  isKaptApplied: Boolean,
) : AbstractTransform(
  coordinates = coordinates,
  declarations = declarations,
  explicitSourceSets = explicitSourceSets,
  configurationNames = configurationNames,
  dependencyGraph = dependencyGraph,
  buildPath = buildPath,
  isKaptApplied = isKaptApplied,
) {

  override fun reduce(usages: Set<Usage>): Set<Advice> {
    val advice = mutableSetOf<Advice>()

    val declarations = declarations.forCoordinates(coordinates)

    val reducedUsages = reduceUsages(usages.toMutableSet())
    computeAdvice(advice, reducedUsages, declarations.toMutableSet())

    return simplify(advice)
  }
  
  /** Reduce usages to fewest possible (1+). */
  private fun reduceUsages(usages: MutableSet<Usage>): MutableSet<Usage> {
    if (usages.isEmpty()) return usages

    val kinds = usages.mapToSet { it.sourceKind.kind }
    check(kinds.size == 1) { "Expected a single ${SourceKind::class.java.simpleName}. Got: $kinds" }

    // This could be a JVM module or an Android module only analyzing a singe variant. For the latter, we need to
    // transform it into a "main" variant.
    return if (usages.size == 1) {
      val usage = usages.first()
      Usage(
        buildType = null,
        flavor = null,
        sourceKind = usage.sourceKind.base(),
        bucket = usage.bucket,
        reasons = usage.reasons,
      ).intoMutableSet()
    } else if (!isSingleBucketForSingleVariant(usages)) {
      val usagesBySourceSet = mutableMapOf<String, Usage>()
      usages.forEach { usage ->
        usagesBySourceSet.merge(usage.sourceKind.name, usage) { acc, inc ->
          Usage(
            buildType = null,
            flavor = null,
            // TODO(tsr): this is lossy. Maybe the solution is to craft an artificial classpath for 'commonX' SourceKinds.
            //  `acc` might have compileClasspathName=androidCompileClasspath, runtimeClasspathName=androidRuntimeClasspath
            //  `inc` might have compileClasspathName=jvmCompileClasspath, runtimeClasspathName=jvmRuntimeClasspath
            sourceKind = acc.sourceKind,
            bucket = acc.bucket.highest(inc.bucket),
            reasons = acc.reasons.plus(inc.reasons)
          )
        }
      }

      usagesBySourceSet.values.toMutableSet()
    } else {
      // More than one usage, but all in the same bucket with the same variant. We reduce the usages to a single usage.
      val usage = usages.first()
      Usage(
        buildType = null,
        flavor = null,
        // TODO(tsr): this is lossy. There isn't a true "base" concept in KMP.
        sourceKind = usage.sourceKind.base(),
        bucket = usage.bucket,
        reasons = usages.flatMapToSet { it.reasons },
      ).intoMutableSet()
    }
  }

  /** Turn usage information into actionable advice. */
  private fun computeAdvice(
    advice: MutableSet<Advice>,
    usages: MutableSet<Usage>,
    declarations: MutableSet<Declaration>,
  ) {
    val usageIter = usages.iterator()
    while (usageIter.hasNext()) {
      val usage = usageIter.next()
      val declarationsForVariant = declarations.filterToSet { declaration ->
        usage.sourceKind.name == DependencyScope.sourceSetName(declaration.configurationName)
      }

      // We have a declaration on the same variant as the usage. Remove or change it, if necessary.
      if (declarationsForVariant.isNotEmpty()) {
        // drain
        declarations.removeAll(declarationsForVariant)
        usageIter.remove()

        declarationsForVariant.forEach { decl ->
          if (
            usage.bucket == Bucket.NONE
            // Don't remove an undeclared usage (this would make no sense)
            && Reason.Undeclared !in usage.reasons
            // Don't remove a declaration on compileOnly, compileOnlyApi, providedCompile
            && decl.bucket(configurationNames) != Bucket.COMPILE_ONLY
            // Don't remove a declaration on runtimeOnly
            && decl.bucket(configurationNames) != Bucket.RUNTIME_ONLY
          ) {
            advice += Advice.ofRemove(
              coordinates = declarationCoordinates(decl),
              declaration = decl
            )
          } else if (
            usage.bucket != Bucket.NONE
            // Don't change a match, it's correct!
            && !usage.bucket.matches(decl, configurationNames)
            // Don't change a declaration on compileOnly, compileOnlyApi, providedCompile
            && decl.bucket(configurationNames) != Bucket.COMPILE_ONLY
            // Don't change a declaration on runtimeOnly
            && decl.bucket(configurationNames) != Bucket.RUNTIME_ONLY
          ) {
            advice += Advice.ofChange(
              coordinates = declarationCoordinates(decl),
              fromConfiguration = decl.configurationName,
              toConfiguration = mapper.toConfiguration(usage)
            )
          }
        }
      }
    }

    // Any remaining usages should be added
    addRemainingUsages(usages, advice)

    // Any remaining declarations should be removed
    removeRemainingDeclarations(declarations, advice)
  }

  /**
   * Simply advice by transforming matching pairs of add-advice and remove-advice into a single change-advice. Also
   * strips out confusing and verbose advice to change/add dependencies for the same product flavor.
   *
   * In addition, strip advice that would add redundant declarations in related source sets, or which would upgrade test
   * dependencies.
   */
  private fun simplify(advice: MutableSet<Advice>): Set<Advice> {
    val (add, remove) = advice.mutPartitionOf(
      { it.isAdd() || it.isCompileOnly() },
      { it.isRemove() || it.isRemoveCompileOnly() },
    )

    remove.forEach { theRemove ->
      add
        .singleOrNull { theAdd -> theRemove.coordinates == theAdd.coordinates }
        ?.let { theAdd ->
          advice -= theAdd
          advice -= theRemove
          add -= theAdd

          advice += Advice.ofChange(
            coordinates = theRemove.coordinates,
            fromConfiguration = theRemove.fromConfiguration!!,
            toConfiguration = theAdd.toConfiguration!!
          )
        }
    }

    // sometimes we'll get advice to add the same thing to multiple configurations that are already related. E.g.:
    // 1. add `androidx.compose.runtime:runtime-android` to `androidHostTestImplementation`
    // 2. add `androidx.compose.runtime:runtime-android` to `commonMainImplementation`
    // `androidHostTestImplementation` effectively extends from `commonMainImplementation`, so we want to remove it.
    if (add.size > 1) {
      val sourceSetAndConfigurations = add.map { SourceSetAndConfiguration.of(it) }
      val lca = kmpSourceGraph.graph.lowestCommonAncestorOrNull(
        KmpSourceKind.COMMON_MAIN_NAME,
        sourceSetAndConfigurations.sourceSetNames(),
      )

      // This is only valid if the LCA is in the set of add-advice, otherwise we need to keep it all.
      val sourceSetNames = sourceSetAndConfigurations.map { it.sourceSetName }
      if (lca != null && lca in sourceSetNames) {
        val badConfigurationNames = sourceSetAndConfigurations
          .filter { it.sourceSetName != lca }
          .map { it.toConfiguration }
        advice.removeIf { it.toConfiguration in badConfigurationNames }
      }
    }

    // reduce "add to commonMainApi and add to commonTestImplementation" to "add to commonMainApi"
    if (add.any { it.toConfiguration!!.startsWith(KmpSourceKind.COMMON_MAIN_NAME) }) {
      advice.removeIf { it.toConfiguration?.startsWith(KmpSourceKind.COMMON_TEST_NAME) == true }
    }

    // In some cases, a dependency might be non-transitive but still not be "declared" in a build script. For example, a
    // custom source set could extend another source set. In such a case, we don't want to suggest a user declare that
    // dependency. We can detect this by looking at the dependency graph related to the given source set.
    // if on some add-advice...
    // ...the fromConfiguration == null and toConfiguration == functionalTestApi (for example),
    // ...and if the dependency graph contains the dependency with a node at functionalTest directly from the root,
    // => we need to remove that advice.

    return advice.asSequence()
      .filterNot { isDeclaredInRelatedSourceSet(advice, it) }
      .map { downgradeTestDependencies(it) }
      .toSet()
  }

  /**
   * We don't want to be forced to redeclare dependencies in related source sets. Consider (pseudocode):
   * ```
   * // build.gradle
   * sourceSets.functionalTest.extendsFrom sourceSets.test
   *
   * dependencies {
   *   testImplementation 'foo:bar:1.0'
   *   // functionalTestImplementation will also "inherit" the 'foo:bar:1.0' dependency.
   * }
   * ```
   *
   * nb: returning false means "keep this advice."
   */
  override fun isDeclaredInRelatedSourceSet(allAdvice: Set<Advice>, advice: Advice): Boolean {
    if (!advice.isAnyAdd()) return false

    val sourceSetName = DependencyScope.sourceSetName(advice.toConfiguration!!)

    // With explicit source sets, a source set may not be related to any other.
    if (explicitFor(sourceSetName)) return false

    val isTestRelated = sourceSetName?.let { DependencyScope.isTestRelated(it) } == true

    // Don't strip advice that improves correctness (e.g., declaring something on an "api-like" configuration).
    // Unless it's api-like on a test source set, which makes no sense.
    if (advice.isToApiLike() && !isTestRelated) return false

    // Instead of attempting a complex algorithm to get it "just right", if we see ANY downgrade advice, we bail out.
    // This particular function is already an optimization to support a scenario we arguably shouldn't, leading to
    // increasingly complex and brittle code. That is, it supports the special case that main deps are generally
    // visible to test. Perhaps we should just stop doing that.
    val anyDowngrade = allAdvice.any { it.isDowngrade() }
    if (anyDowngrade) return false

    val sourceSets = directDependencies[advice.coordinates.identifier].mapToSet { sourceKind -> sourceKind.name }

    // If the advice is to add something to `commonTest`, and it's already on `<something>Main`, then we assume it's
    // already visible to `commonTest` and there's no need to explicitly add it. I'm uncertain about this heuristic.
    if (sourceSetName == KmpSourceKind.COMMON_TEST_NAME && sourceSets.any { it.endsWith("Main") }) {
      return true
    }

    // There's "no point" in adding a new declaration when that dependency is already available as a direct dependency,
    // UNLESS we also happen to have some advice that might DOWNGRADE/REMOVE that declaration. For example, we might be
    // about to advise the user to remove an `implementation` dependency, in which case the advice to also add a
    // `testImplementation` dependency IS NOT redundant and SHOULD NOT be filtered out.
    return sourceSetName in sourceSets
  }

  private class SourceSetAndConfiguration(
    val sourceSetName: String,
    val toConfiguration: String,
  ) {
    companion object {
      fun of(advice: Advice): SourceSetAndConfiguration {
        val toConfiguration = requireNotNull(advice.toConfiguration) { "Expected add-advice. Was $advice" }
        val sourceSetName = requireNotNull(DependencyScope.sourceSetName(toConfiguration)) {
          "Expected non-null sourceSetName. Couldn't compute from toConfiguration='$toConfiguration'"
        }

        return SourceSetAndConfiguration(
          sourceSetName = sourceSetName,
          toConfiguration = toConfiguration,
        )
      }

      fun List<SourceSetAndConfiguration>.sourceSetNames(): List<String> = map { it.sourceSetName }
    }
  }
}
