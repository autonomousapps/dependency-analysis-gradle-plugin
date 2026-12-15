// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.reason

import com.autonomousapps.graph.Graphs.shortestPath
import com.autonomousapps.internal.utils.Colors
import com.autonomousapps.internal.utils.Colors.colorize
import com.autonomousapps.internal.utils.appendReproducibleNewLine
import com.autonomousapps.internal.utils.lowercase
import com.autonomousapps.model.Advice
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.IncludedBuildCoordinates
import com.autonomousapps.model.ProjectCoordinates
import com.autonomousapps.model.internal.DependencyGraphView
import com.autonomousapps.model.internal.intermediates.BundleTrace
import com.autonomousapps.model.internal.intermediates.Reason
import com.autonomousapps.model.internal.intermediates.Usage
import com.autonomousapps.model.source.SourceKind
import com.autonomousapps.tasks.ReasonTask

@Suppress("UnstableApiUsage") // guava
internal class DependencyAdviceExplainer(
  private val project: ProjectCoordinates,
  private val buildPath: String,
  private val requested: Coordinates,
  private val requestedCapability: String,
  private val usages: Set<Usage>,
  private val advice: Set<Advice>,
  private val dependencyGraph: Map<String, DependencyGraphView>,
  private val bundleTraces: Set<BundleTrace>,
  private val wasFiltered: Boolean,
  private val dependencyMap: ((String) -> String?)? = null
) : ReasonTask.Explainer {

  private val ruleLength = 60

  override fun computeReason() = buildString {
    // Header
    appendReproducibleNewLine()
    append(Colors.BOLD)
    appendReproducibleNewLine("-".repeat(ruleLength))

    append("You asked about the dependency '${printableIdentifier(requested)}'")
    if (requestedCapability.isNotBlank()) {
      append(", with the capability '$requestedCapability'")
    }
    append(".")

    appendReproducibleNewLine(Colors.NORMAL)
    appendReproducibleNewLine(adviceText())
    append(Colors.BOLD)
    append("-".repeat(ruleLength))
    appendReproducibleNewLine(Colors.NORMAL)

    // Shortest path
    dependencyGraph.forEach { printGraph(it.value) }

    // Usages
    printUsages()
  }

  private val bundle = "bundle".colorize(Colors.BOLD)

  private fun adviceText(): String {
    if (advice.isEmpty()) {
      return if (bundleTraces.isNotEmpty()) {
        when (val trace = findTrace() ?: error("There must be a match. Available traces: $bundleTraces")) {
          is BundleTrace.DeclaredParent -> {
            "There is no advice regarding this dependency.\nIt was removed because it matched a $bundle rule for " +
              "${printableIdentifier(trace.parent).colorize(Colors.BOLD)}, which is already declared."
          }

          is BundleTrace.UsedChild -> {
            "There is no advice regarding this dependency.\nIt was removed because it matched a $bundle rule for " +
              "${printableIdentifier(trace.child).colorize(Colors.BOLD)}, which is declared and used."
          }

          is BundleTrace.PrimaryMap -> {
            "There is no advice regarding this dependency.\nIt was removed because it matched a $bundle rule for " +
              "${printableIdentifier(trace.primary).colorize(Colors.BOLD)}, which is already present in the dependency graph."
          }
        }
      } else if (wasFiltered) {
        val exclude = "exclude".colorize(Colors.BOLD)
        "There is no advice regarding this dependency.\nIt was removed because it matched an $exclude rule."
      } else {
        "There is no advice regarding this dependency."
      }
    }

    val builder = StringBuilder()

    advice.forEach { a ->
      val text = when {
        a.isAdd() -> {
          val trace = findTrace()
          if (trace != null) {
            check(trace is BundleTrace.PrimaryMap) { "Expected a ${BundleTrace.PrimaryMap::class.java.simpleName}" }

            "You have been advised to add this dependency to '${a.toConfiguration!!.colorize(Colors.GREEN)}'.\n" +
              "It matched a $bundle rule: ${printableIdentifier(trace.primary).colorize(Colors.BOLD)} was substituted for ${
                printableIdentifier(trace.subordinate).colorize(Colors.BOLD)
              }."
          } else {
            "You have been advised to add this dependency to '${a.toConfiguration!!.colorize(Colors.GREEN)}'."
          }
        }

        a.isRemove() || a.isProcessor() -> {
          "You have been advised to remove this dependency from '${a.fromConfiguration!!.colorize(Colors.RED)}'."
        }

        a.isChange() || a.isChangeToRuntimeOnly() || a.isCompileOnly() -> {
          val base =
            "You have been advised to change this dependency to '${a.toConfiguration!!.colorize(Colors.GREEN)}' from '${
              a.fromConfiguration!!.colorize(Colors.YELLOW)
            }'."

          val trace = findTrace()
          if (trace != null) {
            "$base\nIt matched a $bundle rule: ${printableIdentifier(trace.top).colorize(Colors.BOLD)} was substituted for ${
              printableIdentifier(trace.bottom).colorize(Colors.BOLD)
            }."
          } else {
            base
          }
        }

        else -> error("Unknown advice type: $advice")
      }

      if (builder.isNotEmpty()) {
        // If we've already added some text, we need to insert a newline before adding more.
        builder.appendLine()
      }
      builder.append(text)
    }

    return builder.toString()
  }

  // TODO(tsr): what are the valid scenarios? How many traces could there be for a single target?
  private fun findTrace(): BundleTrace? = bundleTraces.find { trace ->
    trace.top.gav() == requested.gav() || trace.bottom.gav() == requested.gav()
  }

  private fun StringBuilder.printGraph(graphView: DependencyGraphView) {
    val name = graphView.configurationName

    // Find the complete Coordinates (including variant identification) in the graph (if available)
    val targetInGraph = graphView.graph.nodes().firstOrNull { node ->
      node.normalized(buildPath) == requested
    }

    if (targetInGraph == null) {
      appendReproducibleNewLine()
      append(Colors.BOLD)
      appendReproducibleNewLine(
        "There is no path from ${project.printableName()} to ${printableIdentifier(requested)} for $name"
      )
      appendReproducibleNewLine(Colors.NORMAL)
      return
    }

    val nodes = graphView.graph.shortestPath(source = project, target = targetInGraph)

    appendReproducibleNewLine()
    append(Colors.BOLD)
    // append("Shortest path from ${project.printableName()} to ${printableIdentifier(target)} for $name:")
    append("Shortest path from ${project.printableName()} to ${printableIdentifier(requested)} for $name:")
    appendReproducibleNewLine(Colors.NORMAL)
    appendReproducibleNewLine(project.gav())

    nodes.drop(1).forEachIndexed { i, node ->
      append("      ".repeat(i))
      append("\\--- ")
      append(humanReadableGav(node))
      printCapabilities(node)
      appendReproducibleNewLine()
    }
  }

  private fun StringBuilder.printCapabilities(node: Coordinates) {
    val capabilities = node.gradleVariantIdentification.capabilities.filterNot { it == node.identifier }

    if (capabilities.isNotEmpty()) {
      val capabilityString = capabilities.map { it.removePrefix("${node.identifier}-") }
      append(" (capabilities: $capabilityString)")
    }
  }

  private fun StringBuilder.printUsages() {
    if (usages.isEmpty()) {
      appendReproducibleNewLine()
      appendReproducibleNewLine("No compile-time usages detected for this runtime-only dependency.")
      return
    }


    usages
      .simplify()
      .forEach { usage ->
        appendReproducibleNewLine()
        sourceText(usage).let { txt ->
          append(Colors.BOLD)
          appendReproducibleNewLine(txt)
          append("-".repeat(txt.length))
          appendReproducibleNewLine(Colors.NORMAL)
        }

        val reasons = usage.reasons.filter { reason ->
          reason !is Reason.Unused && reason !is Reason.Undeclared && reason !is Reason.Excluded
        }
        val excluded = usage.reasons.filterIsInstance<Reason.Excluded>()
        val isCompileOnly = reasons.any { it is Reason.Annotations }

        reasons
          .map { reason ->
            val prefix = when (usage.kind) {
              SourceKind.MAIN_KIND -> ""
              SourceKind.CUSTOM_JVM_KIND -> usage.name
              else -> "test"
            }
            reason.reason(prefix, isCompileOnly)
          }
          // A bit of a gross way to sort/merge the output. In a real project, the output now looks like this:
          // ```
          // Source: commonMain
          // ------------------
          // * Exposes 10 classes, 5 of which are shown: dev.zacsweers.fieldspottr.data.Areas, dev.zacsweers.fieldspottr.data.Field, dev.zacsweers.fieldspottr.data.FieldGroup, kotlinx.collections.immutable.ImmutableList, kotlinx.collections.immutable.ImmutableMap (implies commonMainApi).
          // * Exposes 4 classes: dev.zacsweers.fieldspottr.data.Areas, dev.zacsweers.fieldspottr.data.AvailabilityManifest, dev.zacsweers.fieldspottr.data.Field, dev.zacsweers.fieldspottr.data.FieldGroup (implies commonMainApi).
          // * Imports 10 classes, 5 of which are shown: dev.zacsweers.fieldspottr.data.Area, dev.zacsweers.fieldspottr.data.Areas, dev.zacsweers.fieldspottr.data.BbpAvailability, dev.zacsweers.fieldspottr.data.Field, dev.zacsweers.fieldspottr.data.FieldGroup (implies commonMainImplementation).
          // * Imports 6 classes, 5 of which are shown: dev.zacsweers.fieldspottr.data.Area, dev.zacsweers.fieldspottr.data.Areas, dev.zacsweers.fieldspottr.data.BbpAvailability, dev.zacsweers.fieldspottr.data.Field, dev.zacsweers.fieldspottr.data.FieldGroup (implies commonMainImplementation).
          // * Uses 12 classes, 5 of which are shown: dev.zacsweers.fieldspottr.data.Area, dev.zacsweers.fieldspottr.data.Areas, dev.zacsweers.fieldspottr.data.Areas$Companion, dev.zacsweers.fieldspottr.data.AvailabilityAreaFeed, dev.zacsweers.fieldspottr.data.AvailabilityAreaFeed$Companion (implies commonMainImplementation).
          // * Uses 5 constants: COVERAGE_KIND, COVERAGE_KIND, LEGACY_BUSY_KIND, OPEN_PLAY_KIND, UNAVAILABLE_KIND (implies commonMainImplementation).
          // ```
          // I think that, ideally, the same kinds of reason would all be merged together. But I can live with this for
          // now. This is an artifact of the fact that we have multiple compilations that all reduce to the commonMain
          // source set.
          .sorted()
          .forEach { reason ->
            append("* ")
            appendReproducibleNewLine(reason)
          }

        if (excluded.isNotEmpty()) {
          appendReproducibleNewLine("This dependency has been excluded from dependency resolution.")
        } else if (reasons.isEmpty()) {
          appendReproducibleNewLine("(no usages)")
        }
      }
  }

  private data class ReasonableUsage(
    val name: String,
    val kind: String,
    val reasons: MutableSet<Reason>,
  )

  // In the KMP case, we can have multiple usages with the same SourceKind.name, which leads to confusing output. Each
  // is from a different compilation.
  private fun Set<Usage>.simplify(): Collection<ReasonableUsage> {
    val map = sortedMapOf<String, ReasonableUsage>()
    forEach { usage ->
      val name = usage.sourceKind.name
      val kind = usage.sourceKind.kind
      val reasons = usage.reasons

      val reasonableUsage = ReasonableUsage(
        name = name,
        kind = kind,
        reasons = reasons.toMutableSet(),
      )

      // we need `name, kind` for android
      map.merge("$name, $kind", reasonableUsage) { acc, inc ->
        acc.apply { this.reasons.addAll(inc.reasons) }
      }
    }

    return map.values
  }

  /**
   * Returns a human-readable identifier for [coordinates], taking into account plugin- and user-supplied mappings, e.g.
   * to handle version catalog accessors.
   */
  private fun printableIdentifier(coordinates: Coordinates): String {
    val gav = humanReadableGav(coordinates)
    val mapped = dependencyMap?.invoke(gav) ?: dependencyMap?.invoke(coordinates.identifier)

    return if (!mapped.isNullOrBlank()) "$gav ($mapped)" else gav
  }

  /** Strip the root project name prefix off of "included build" dependencies for more readable output. */
  private fun humanReadableGav(coordinates: Coordinates): String {
    return if (coordinates is IncludedBuildCoordinates) {
      if (coordinates.resolvedProject.buildPath == project.buildPath) {
        coordinates.resolvedProject.identifier
      } else {
        coordinates.gav()
      }
    } else {
      coordinates.gav()
    }
  }

  private fun ProjectCoordinates.printableName(): String {
    val gav = gav()
    return if (gav == ":") "root project" else gav
  }

  private fun sourceText(usage: ReasonableUsage): String = when {
    usage.name in listOf(SourceKind.MAIN_NAME, SourceKind.TEST_NAME)
      || usage.kind == SourceKind.CUSTOM_JVM_KIND -> "Source: ${usage.name}"

    // Android, I think:
    else -> "Source: ${usage.name}, ${usage.kind.lowercase()}"
  }
}
