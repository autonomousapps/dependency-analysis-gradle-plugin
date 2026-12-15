// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.visitor

import com.autonomousapps.internal.graph.supers.SuperNode
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.DuplicateClass
import com.autonomousapps.model.internal.declaration.Declaration
import com.autonomousapps.model.internal.Dependency
import com.autonomousapps.model.internal.DependencyGraphView
import com.autonomousapps.model.internal.ExcludedIdentifier
import com.autonomousapps.model.internal.ProjectVariant
import com.autonomousapps.model.internal.intermediates.producer.BinaryClass
import com.google.common.graph.Graph

internal interface GraphViewVisitor {
  fun visit(dependency: Dependency, context: Context)
  fun visit(excludedIdentifier: ExcludedIdentifier, context: Context)

  interface Context {
    val project: ProjectVariant
    val dependencies: Set<Dependency>
    val graph: DependencyGraphView
    val graphRuntime: DependencyGraphView?
    val declarations: Set<Declaration>
    val duplicateClasses: Set<DuplicateClass>

    val binaryClasses: Map<Coordinates, Set<BinaryClass>>

    /** Graph from child classes up through super classes and interfaces, up to `java/lang/Object`. */
    val superGraph: Graph<SuperNode>
  }
}
