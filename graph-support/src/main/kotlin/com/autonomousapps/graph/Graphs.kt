// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.graph

import com.google.common.graph.Graph
import com.google.common.graph.Graphs as GuavaGraphs

public object Graphs {

  /**
   * Return the [DominanceTree] representation of `this` [Graph], using [root] as the root.
   *
   * @see [dominatorTree]
   */
  public fun <N : Any> Graph<N>.dominanceTree(): DominanceTree<N> = DominanceTree(this)

  /**
   * Return the [dominator tree][DominanceTree] representation of `this` [Graph], using [root] as the root. Identical to
   * [dominanceTree], but uses the correct mathematical terminology.
   */
  public fun <N : Any> Graph<N>.dominatorTree(): DominanceTree<N> = DominanceTree(this)

  /**
   * Find the [lowest common ancestor](https://en.wikipedia.org/wiki/Lowest_common_ancestor) of [nodes] in
   * [this graph][this] with [root].
   *
   * Throws if any of these invariants are violated:
   * 1. [nodes] is empty.
   * 2. No common ancestor between [nodes] can be found.
   * 3. If any of [nodes] are not in `this` [Graph].
   *
   * nb: the direction of the graph obviously makes a big difference in the results of this function. The way this is
   * used currently, the graph starts out reversed (with edges following depends-on relationships, rather than
   * dependency relationships).
   *
   * @see [lowestCommonAncestorOrNull]
   */
  public fun <N : Any> Graph<N>.lowestCommonAncestor(root: N, nodes: Iterable<N>): N {
    require(nodes.iterator().hasNext()) { "Expected 'nodes' to contain at least one element." }

    val ancestors = nodes
      .map { node -> reachableNodes(node, false) }
      .reduce { acc, nodes -> acc.intersect(nodes) }

    require(ancestors.isNotEmpty()) {
      """
        Found no common ancestors between nodes '$nodes' in graph '$this' with root '$root'.
        
        Please file an issue at https://github.com/autonomousapps/dependency-analysis-gradle-plugin/issues.
      """.trimIndent()
    }

    return if (ancestors.size == 1) {
      ancestors.first()
    } else {
      reversed().topological(root).intersect(ancestors).last()
    }
  }


  /**
   * Find the [lowest common ancestor](https://en.wikipedia.org/wiki/Lowest_common_ancestor) of [nodes] in
   * [this graph][this] with [root].
   *
   * Returns null if no common ancestor between [nodes] can be found.
   *
   * Throws if either of these invariants are violated:
   * 1. [nodes] is empty.
   * 2. If any of [nodes] are not in `this` [Graph].
   *
   * nb: the direction of the graph obviously makes a big difference in the results of this function. The way this is
   * used currently, the graph starts out reversed (with edges following depends-on relationships, rather than
   * dependency relationships).
   *
   * @see [lowestCommonAncestor]
   */
  public fun <N : Any> Graph<N>.lowestCommonAncestorOrNull(root: N, nodes: Iterable<N>): N? {
    require(nodes.iterator().hasNext()) { "Expected 'nodes' to contain at least one element." }

    val ancestors = nodes
      .map { node -> reachableNodes(node, false) }
      .reduceOrNull { acc, nodes -> acc.intersect(nodes) }
      ?: return null

    return if (ancestors.isEmpty()) {
      null
    } else if (ancestors.size == 1) {
      ancestors.first()
    } else {
      reversed().topological(root).intersect(ancestors).last()
    }
  }

  /**
   * Returns all nodes in this graph that are reachable from [node], optionally including `node` if [excludeSelf] is
   * `false` (it is `true`, or excluded, by default).
   */
  public fun <N : Any> Graph<N>.reachableNodes(node: N, excludeSelf: Boolean = true): Set<N> {
    val reachable = GuavaGraphs.reachableNodes(this, node)
    return if (excludeSelf) {
      reachable.filterNotTo(HashSet()) { it == node }
    } else {
      reachable
    }
  }

  /**
   * Returns all nodes in this graph that are reachable from the first node to match [predicate], excluding that node.
   */
  public fun <N : Any> Graph<N>.reachableNodes(predicate: (N) -> Boolean): Set<N> {
    return reachableNodes(true, predicate)
  }

  /**
   * Returns all nodes in this graph that are reachable from the first node to match [predicate], optionally including
   * that node if [excludeSelf] is `false`.
   */
  public fun <N : Any> Graph<N>.reachableNodes(excludeSelf: Boolean, predicate: (N) -> Boolean): Set<N> {
    val node = nodes().firstOrNull(predicate) ?: return emptySet()

    val reachable = GuavaGraphs.reachableNodes(this, node)
    return if (excludeSelf) {
      reachable.filterNotTo(HashSet()) { it == node }
    } else {
      reachable
    }
  }

  /** Returns all nodes in this graph that are reachable from all nodes matching [predicate]. */
  public fun <N : Any> Graph<N>.reachableNodesMatching(predicate: (N) -> Boolean): Set<N> {
    return nodes().asSequence()
      .filter(predicate)
      .flatMap { node -> GuavaGraphs.reachableNodes(this, node) }
      .toSet()
  }

  /** Returns a reversed version of [this][Graph] graph. */
  public fun <N : Any> Graph<N>.reversed(): Graph<N> = GuavaGraphs.transpose(this)

  /**
   * Returns the first node it finds that has an in-degree of 0. This is the root node if this DAG contains only one
   * such node.
   */
  public fun <N : Any> Graph<N>.root(): N = nodes().first {
    inDegree(it) == 0
  }

  /** Returns the list of nodes that have an in-degree of 0. */
  public fun <N : Any> Graph<N>.roots(): List<N> = nodes().filter {
    inDegree(it) == 0
  }

  /** Returns the nodes in this graph that are immediate [predecessors][Graph.predecessors] to [node]. */
  public fun <N : Any> Graph<N>.parents(node: N): Set<N> = predecessors(node)

  /** Returns the nodes in this graph that are immediate [successors][Graph.successors] to [node]. */
  public fun <N : Any> Graph<N>.children(node: N): Set<N> = successors(node)

  /** Returns a [ShortestPath] from [source] to any other node in [this][Graph] graph. */
  public fun <N : Any> Graph<N>.shortestPaths(source: N): ShortestPath<N> {
    return ShortestPath(this, source)
  }

  /**
   * Returns an ordered list of nodes if there is a path from [source] to [target]. If there is no path, returns an
   * empty list.
   */
  public fun <N : Any> Graph<N>.shortestPath(source: N, target: N): Iterable<N> {
    val path = ShortestPath(this, source)
    return path.pathTo(target)
  }

  /**
   * Returns the nodes of this graph in topological order.
   *
   * @see <a href="https://en.wikipedia.org/wiki/Topological_sorting">Topological sorting</a>
   */
  public fun <N : Any> Graph<N>.topological(source: N): Iterable<N> = Topological(this, source).order
}
