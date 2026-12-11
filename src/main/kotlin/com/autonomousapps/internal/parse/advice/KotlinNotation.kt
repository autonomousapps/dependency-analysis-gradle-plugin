// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.parse.advice

import com.autonomousapps.internal.cash.grammar.kotlindsl.model.DependencyDeclaration

/** The group and name prefix that `kotlin("foo")` expands to: `org.jetbrains.kotlin:kotlin-foo`. */
internal const val KOTLIN_MODULE_PREFIX = "org.jetbrains.kotlin:kotlin-"

/** E.g., `implementation(kotlin("stdlib"))` or `"testImplementation"(kotlin("test", "2.0.0"))`. */
private val KOTLIN_NOTATION = Regex("""^\s*(?:"[^"]+"|[\w.]+)\s*\(\s*kotlin\s*\(""")

/**
 * True if this declaration uses the `kotlin(...)` notation of the Kotlin DSL. The parser reports such a declaration
 * with only the module's short name as its path (`stdlib` for `kotlin("stdlib")`).
 */
internal fun DependencyDeclaration.isKotlinNotation(): Boolean = KOTLIN_NOTATION.containsMatchIn(fullText)
