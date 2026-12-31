// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal

import com.autonomousapps.extension.BundleHandler.Companion.KMP_TARGETS
import com.autonomousapps.extension.DependenciesHandler.SerializableBundles
import com.autonomousapps.graph.Graphs.children
import com.autonomousapps.graph.Graphs.reachableNodes
import com.autonomousapps.internal.utils.filterToOrderedSet
import com.autonomousapps.internal.utils.mapToOrderedSet
import com.autonomousapps.model.*
import com.autonomousapps.model.Coordinates.Companion.copy
import com.autonomousapps.model.internal.DependencyGraphView
import com.autonomousapps.model.internal.ProjectType
import com.autonomousapps.model.internal.declaration.Bucket
import com.autonomousapps.model.internal.declaration.ConfigurationNames
import com.autonomousapps.model.internal.declaration.Declaration
import com.autonomousapps.model.internal.intermediates.Usage

/**
 * :proj
 * |
 * B -> unused, not declared, but top of graph (added by plugin)
 * |
 * C -> used as API, part of bundle with B. Should not be declared!
 */
internal class Bundles private constructor(
  private val dependencyUsages: Map<Coordinates, Set<Usage>>,
  private val dependencyGraph: Map<String, DependencyGraphView>,
  private val declarations: Set<Declaration>,
  private val configurationNames: ConfigurationNames,
  private val autoBundleMavenGroups: Boolean,
) {

  // a sort of adjacency-list structure
  private val parentKeyedBundle = mutableMapOf<Coordinates, MutableSet<Coordinates>>()

  // link child/transitive node to parent node (which is directly adjacent to root project node)
  private val parentPointers = mutableMapOf<Coordinates, Coordinates>()

  // if a set of rules has a primary identifier, use this to map advice to it
  private val primaryPointers = mutableMapOf<Coordinates, Coordinates>()

  operator fun set(parentNode: Coordinates, childNode: Coordinates) {
    // nb: parents point to themselves as well. This is what lets DoubleDeclarationsSpec pass.
    parentKeyedBundle.merge(parentNode, mutableSetOf(parentNode, childNode)) { acc, inc ->
      acc.apply { addAll(inc) }
    }
    parentPointers.putIfAbsent(parentNode, parentNode)
    parentPointers.putIfAbsent(childNode, parentNode)
  }

  fun setPrimary(primary: Coordinates, subordinate: Coordinates) {
    primaryPointers.putIfAbsent(subordinate, primary)
  }

  fun findParent(coordinates: Coordinates): Coordinates? = parentPointers[coordinates]

  fun hasParent(coordinates: Coordinates): Boolean = findParent(coordinates) != null

  // TODO(tsr): this could be more computationally efficient, I think
  // TODO(tsr): absolutely add unit tests for this
  fun isAutoGroup(coordinates: Coordinates, originalAdvice: Set<Advice>): Boolean {
    if (!autoBundleMavenGroups) return false
    // We only support external modules with this feature. They're outside our control.
    if (coordinates !is ModuleCoordinates) return false

    val group = coordinates.identifier.substringBefore(':')
    val maybeParents = declarations.filter { declaration -> declaration.identifier.substringBefore(':') == group }

    // If no parent candidates, then we have to keep this add-advice.
    if (maybeParents.isEmpty()) return false

    // Check parent candidates are used by looking for remove-advice (a heuristic).
    val maybeParentIds = maybeParents.mapToOrderedSet { it.identifier }
    val unusedIds = originalAdvice.asSequence()
      .filter { it.isAnyRemove() }
      .map { it.coordinates.identifier }
      .toSortedSet()
    val usedMaybeParentIds = maybeParentIds.filterToOrderedSet { p -> p !in unusedIds }

    // If there are no *used* parent candidates, then we have to keep this add-advice.
    if (usedMaybeParentIds.isEmpty()) return false

    // Finally, check that `coordinates` is actually reachable from the parent candidates (declarations).
    return dependencyGraph.values
      .any { graphView ->
        usedMaybeParentIds.any { maybeParent ->
          coordinates.identifier in graphView.graph
            .reachableNodes { it.identifier == maybeParent }
            .map { it.identifier }
        }
      }
  }

  /**
   * Requirements for calling this method:
   * 1. [hasParent] has already been called and it returns true. Otherwise this method will throw.
   * 2. [addAdvice] is add-advice. Otherwise this method will throw.
   *
   * Can return either [addAdvice] exactly, or a change-advice. Will do the latter when the following is true:
   * 1. [originalCoordinates] is in a bundle with a declared parent.
   * 2. That declared parent is declared on another source set (currently either `commonMain` or `commonTest`) in a
   *    Kotlin Multiplatform (KMP) project.
   * 3. The parent declaration is implementation-scoped and [addAdvice] is api-scoped (that is, we'd like to upgrade).
   *
   * In this case, we suggest changing the parent declaration from `commonMainImplementation` or
   * `commonTestImplementation` to `commonMainApi` or `commonTestApi`, respectively.
   *
   * We do this because KMP is a special case where we know a priori that the commonX source sets are upstream from
   * target-specific source sets. We're being very conservative by only targeting the `implementation` -> `api` upgrade;
   * that is, the goal is to provide _safe_ advice even more than maximally-correct advice. Part of the problem here is
   * we're in an intermediate state where we only support JVM targets: we can't know how the other targets use the
   * common dependencies.
   *
   * @see [maybePrimary]
   */
  fun maybeParent(addAdvice: Advice, originalCoordinates: Coordinates): Advice {
    check(addAdvice.isAdd()) { "Must be add-advice. Was '$addAdvice'." }

    val parent = findParent(originalCoordinates)
      ?: error("No parent for $originalCoordinates. Check 'hasParentInBundle()' before calling this method.")
    val parentCoordinates = preferredCoordinates(parent, addAdvice)

    val preferredBucket = Bucket.of(addAdvice.toConfiguration!!, configurationNames)

    // Get the source set name for the addAdvice. E.g., "jvmMain".
    val adviceSourceSetName = DependencyScope.sourceSetName(addAdvice.toConfiguration)

    // Find all declarations for this dependency. E.g., ["commonMainImplementation", "jvmMainImplementation"].
    val parentDeclarations = declarations.filterToOrderedSet { decl -> decl.identifier == parentCoordinates.identifier }

    // This can happen when the parent dependency is added by a plugin (no declarations). We can't do anything here.
    // See https://github.com/autonomousapps/dependency-analysis-gradle-plugin/issues/1653.
    if (parentDeclarations.isEmpty()) {
      // nb: the only caller of this method (at time of writing!) will throw away the advice if it is unchanged.
      return addAdvice
    }

    // Pick the "highest" one (api > implementation > everything else)
    val declarationSelector: (Declaration) -> Int = { declaration ->
      when (declaration.bucket(configurationNames)) {
        Bucket.API -> 10
        Bucket.IMPL -> 1
        else -> -1
      }
    }

    // Find all declarations for the advice source set. E.g., ["jvmMainImplementation", "jvmMainApi"]. It's been known
    // to happen.
    var parentDeclaration = parentDeclarations
      .filter { declaration -> DependencyScope.sourceSetName(declaration.configurationName) == adviceSourceSetName }
      // Pick the "highest" one (api > implementation > everything else)
      // May be null (there may not be a declaration in the same source set).
      .maxByOrNull(declarationSelector)

    // If there are no declarations within the same source set, look at other source sets (that may be related).
    if (parentDeclaration == null) {
      parentDeclaration = parentDeclarations
        .filter { declaration -> DependencyScope.sourceSetName(declaration.configurationName) != adviceSourceSetName }
        // Pick the "highest" one (api > implementation > everything else)
        // Won't be null (we know there's a declaration _somewhere_).
        .maxBy(declarationSelector)
    }

    val parentBucket = parentDeclaration.bucket(configurationNames)

    // Only change the advice if it's from implementation -> api. We don't change compileOnly or runtimeOnly advice.
    return if (preferredBucket == Bucket.API && parentBucket == Bucket.IMPL) {
      // TODO(tsr): there's a bug that probably impacts all project types, but I've only just noticed while working on KMP.
      val toConfiguration = if (configurationNames.projectType == ProjectType.KMP) {
        when (parentDeclaration.configurationName) {
          // Handle the `commonX` cases
          "commonMainImplementation" -> "commonMainApi"
          "commonTestImplementation" -> "commonTestApi"

          // This means the parent is in the same source set
          else -> addAdvice.toConfiguration
        }
      } else if (parentDeclaration.configurationName == "implementation") {
        "api"
      } else {
        // TODO(tsr): handle any other cases?
        null
      }

      if (toConfiguration != null) {
        Advice.ofChange(
          coordinates = parentCoordinates.withoutDefaultCapability(),
          fromConfiguration = parentDeclaration.configurationName,
          toConfiguration = toConfiguration,
        )
      } else {
        addAdvice
      }
    } else {
      addAdvice
    }

    // TODO(tsr): this broke KMP-related advice.
    //  See `BundleSpec#kmp deps don't get moved to other source sets, breaking the build`
    //  Need to clean up this mess of a method!
//    // We don't touch runtimeOnly or compileOnly advice.
//    return if (preferredBucket != Bucket.RUNTIME_ONLY && preferredBucket != Bucket.COMPILE_ONLY) {
//      if (parentDeclaration.configurationName != addAdvice.toConfiguration) {
//        Advice.ofChange(
//          coordinates = parentCoordinates.withoutDefaultCapability(),
//          fromConfiguration = parentDeclaration.configurationName,
//          toConfiguration = addAdvice.toConfiguration,
//        )
//      } else {
//        addAdvice
//      }
//    } else {
//      addAdvice
//    }
  }

  fun hasUsedChild(coordinates: Coordinates): Boolean {
    val children = parentKeyedBundle[coordinates] ?: return false

    return children.any { child ->
      dependencyUsages[child].orEmpty().any { it.bucket != Bucket.NONE }
    }
  }

  fun findUsedChild(coordinates: Coordinates): Coordinates? {
    val children = parentKeyedBundle[coordinates] ?: return null

    return children.find { child ->
      dependencyUsages[child].orEmpty().any { it.bucket != Bucket.NONE }
    }
  }

  fun maybePrimary(addAdvice: Advice, originalCoordinates: Coordinates): Advice {
    check(addAdvice.isAdd()) { "Must be add-advice" }

    return primaryPointers[originalCoordinates]?.let { primary ->
      val preferredCoordinatesNotation = preferredCoordinates(primary, addAdvice)
      addAdvice.copy(coordinates = preferredCoordinatesNotation.withoutDefaultCapability())
    } ?: addAdvice
  }

  private fun preferredCoordinates(coordinates: Coordinates, advice: Advice): Coordinates {
    return if (coordinates is IncludedBuildCoordinates && advice.coordinates is ProjectCoordinates) {
      coordinates.resolvedProject
    } else {
      coordinates
    }
  }

  companion object {
    private const val GRADLE_PLUGIN_MARKER_SUFFIX = ".gradle.plugin"

    fun of(
      projectPath: String,
      dependencyGraph: Map<String, DependencyGraphView>,
      bundleRules: SerializableBundles,
      autoBundleMavenGroups: Boolean,
      dependencyUsages: Map<Coordinates, Set<Usage>>,
      declarations: Set<Declaration>,
      configurationNames: ConfigurationNames,
      ignoreKtx: Boolean,
    ): Bundles {
      val bundles = Bundles(
        dependencyUsages,
        dependencyGraph,
        declarations,
        configurationNames,
        autoBundleMavenGroups,
      )

      // Implicit KMP bundles that connect `org.jetbrains.compose.ui` to the same artifacts in `androidx.compose.ui`.
      // TODO(tsr): for the -android variant, I think what I'm searching for is chaining primaries, so from
      //  org.jetbrains.compose.ui:ui-tooling-preview -> androidx.compose.ui:ui-tooling-preview -> androidx.compose.ui:ui-tooling-preview-android
      //  The first is the primary for the second, which is the primary for the third. What I have below is a gross
      //  approximation of this.
      dependencyGraph.values.forEach { view ->
        val projectNode = view.graph.nodes().find { node -> node.identifier == projectPath }!!
        view.graph.reachableNodes(projectNode)
          .filter { node -> node.identifier.startsWith("org.jetbrains.compose.ui:") }
          .forEach { jbComposeUiNode ->
            listOfNotNull(
              jbComposeUiNode.identifier.replace("org.jetbrains.compose.ui", "androidx.compose.ui"),
              if (jbComposeUiNode.identifier.endsWith("-android")) null else jbComposeUiNode.identifier.replace(
                "org.jetbrains.compose.ui",
                "androidx.compose.ui"
              ) + "-android"
            ).forEach { androidxId ->
              view.graph.nodes().find { it.identifier == androidxId }
                ?.let { sub ->
                  bundles.setPrimary(jbComposeUiNode, sub)
                  bundles[jbComposeUiNode] = sub
                }
            }
          }
      }

      // Handle bundles with primary entry points
      bundleRules.primaries.forEach { (name, primaryId) ->
        val regexes = bundleRules.rules[name]!!
        dependencyGraph.values.forEach { view ->
          val projectNode = view.graph.nodes().find { node -> node.identifier == projectPath }!!
          view.graph.reachableNodes(projectNode)
            .find { child -> child.matches(primaryId) }
            ?.let { primaryNode ->
              val subordinateNodes = view.graph.reachableNodes(primaryNode)
              subordinateNodes
                .filter { subordinateNode ->
                  regexes.any { regex -> subordinateNode.matches(regex) }
                }
                .forEach { subordinateNode -> bundles.setPrimary(primaryNode, subordinateNode) }
            }
        }
      }

      // Handle bundles that don't have a primary entry point
      dependencyGraph.values.forEach { view ->
        // Find the node that represents the current project, which always exists in the graph
        val projectNode = view.graph.nodes().find { node -> node.identifier == projectPath }!!
        view.graph.children(projectNode).forEach { parentNode ->
          val rules = bundleRules.matchingBundles(parentNode)

          // handle user-supplied bundles
          if (rules.isNotEmpty()) {
            val reachableNodes = view.graph.reachableNodes(parentNode)
            rules.values
              .forEach { regexes ->
                reachableNodes
                  .filter { childNode -> regexes.any { regex -> childNode.matches(regex) } }
                  .forEach { childNode -> bundles[parentNode] = childNode }
              }
          }

          // handle dynamic ktx bundles
          if (ignoreKtx) {
            if (parentNode.identifier.endsWith("-ktx")) {
              val baseId = parentNode.identifier.substringBeforeLast("-ktx")
              view.graph.children(parentNode)
                .find { child -> child.matches(baseId) }
                ?.let { child -> bundles[parentNode] = child }
            }
          }

          // handle Gradle plugin marker artifacts
          if (parentNode.identifier.endsWith(GRADLE_PLUGIN_MARKER_SUFFIX)) {
            view.graph.children(parentNode)
              .singleOrNull()
              ?.let { child -> bundles[parentNode] = child }
          }

          fun implicitKmpBundleFor(targetSuffix: Regex) {
            val candidate = "${parentNode.identifier}${targetSuffix}".toRegex(RegexOption.IGNORE_CASE)
            view.graph.children(parentNode)
              .find { child -> child.matches(candidate) }
              ?.let { child -> bundles[parentNode] = child }
          }

          // Implicit KMP bundles supported targets (inverse form compared to ktx)
          KMP_TARGETS.forEach { targetSuffix -> implicitKmpBundleFor(targetSuffix) }
        }

        // handle Gradle plugin marker artifacts buried in the graph
        view.graph.nodes()
          .filter { node -> node.identifier.endsWith(GRADLE_PLUGIN_MARKER_SUFFIX) }
          .mapNotNull { markerArtifact ->
            val plugin = view.graph.children(markerArtifact).singleOrNull()
            if (plugin != null) {
              markerArtifact to plugin
            } else {
              null
            }
          }
          .forEach { (markerArtifact, plugin) ->
            bundles.setPrimary(markerArtifact, plugin)
          }

        fun implicitKmpPrimaryFor(targetSuffix: Regex) {
          view.graph.nodes()
            .filter { node -> targetSuffix.containsMatchIn(node.identifier) }
            .mapNotNull { candidate ->
              val kmpIdentifier = candidate.identifier.substring(0, targetSuffix.indexOf(candidate.identifier))
              val kmp = candidate.copy(
                kmpIdentifier,
                GradleVariantIdentification(setOf(kmpIdentifier), candidate.gradleVariantIdentification.attributes),
              )
              if (view.graph.hasEdgeConnecting(kmp, candidate)) {
                kmp to candidate
              } else {
                null
              }
            }
            .forEach { (kmp, candidate) ->
              bundles.setPrimary(kmp, candidate)
            }
        }

        // Find implicit bundles buried in the graph
        KMP_TARGETS.forEach { targetSuffix -> implicitKmpPrimaryFor(targetSuffix) }
      }

      return bundles
    }
  }
}

private fun Regex.indexOf(str: String): Int {
  val matchResult = find(str) ?: error("No match found with regex '$this' and string '$str'.")
  return matchResult.range.first
}

internal fun Coordinates.matches(primaryId: String): Boolean {
  return identifier == primaryId || this is IncludedBuildCoordinates && resolvedProject.identifier == primaryId
}

internal fun Coordinates.matches(regex: Regex): Boolean {
  return regex.matches(identifier) || this is IncludedBuildCoordinates && regex.matches(resolvedProject.identifier)
}
