// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("UnstableApiUsage")

package com.autonomousapps.extension

import com.autonomousapps.internal.matches
import com.autonomousapps.model.Coordinates
import org.gradle.api.*
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Input
import java.io.Serializable
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * ```
 * dependencyAnalysis {
 *   structure {
 *     // Set the given map. Used when printing advice and rewriting build scripts.
 *     map.set(/* map */)
 *
 *     // put a single key: value pair into the map. Used when printing advice and rewriting build scripts.
 *     map.put(key, value)
 *
 *     // put all entries from the given map into the map. Used when printing advice and rewriting build scripts.
 *     map.putAll(/* map */)
 *
 *     // require related source sets to explicitly declare dependencies. Ignore that they might inherit a classpath.
 *     explicitSourceSets()
 *
 *     // require related source sets to explicitly declare dependencies. Ignore that they might inherit a classpath.
 *     explicitSourceSets(/* set of source sets */)
 *
 *     // Set to true to instruct the plugin to not suggest replacing -ktx dependencies with non-ktx dependencies.
 *     ignoreKtx(<true|false>) // default: false
 *
 *     // Set to true to use parentheses syntax for Groovy build script dependencies.
 *     useParenthesesForGroovy(<true|false>) // default: false
 *
 *     bundle("kotlin-stdlib") {
 *       // 1: include all in group as a single logical dependency
 *       includeGroup("org.jetbrains.kotlin")
 *
 *       // 2: include all supplied dependencies as a single logical dependency
 *       includeDependency("org.jetbrains.kotlin:kotlin-stdlib")
 *       includeDependency("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
 *
 *       // 3: include all dependencies that match the regex as a single logical dependency
 *       include(".*kotlin-stdlib.*")
 *     }
 *
 *     // Automatically create bundles for every maven group
 *     // Incubating
 *     autoBundleMavenGroups()
 *   }
 * }
 * ```
 */
public abstract class DependenciesHandler @Inject constructor(objects: ObjectFactory) {

  internal companion object {
    /** Sentinel value indicating that, if explicit source sets are opted into, it's all of them. */
    const val EXPLICIT_SOURCE_SETS_ALL = "__ALL"

    /** Returns true if [explicitSourceSets] is set to [all][EXPLICIT_SOURCE_SETS_ALL] source sets. */
    fun isExplicitForAll(explicitSourceSets: Set<String>): Boolean {
      return explicitSourceSets.singleOrNull { it == EXPLICIT_SOURCE_SETS_ALL } != null
    }

    /** Transform [map] into lambda function. Returns requested key as value if key isn't present. */
    fun Map<String, String>.toLambda(): (String) -> String? = { s ->
      get(s)
    }
  }

  public val map: MapProperty<String, String> = objects.mapProperty(String::class.java, String::class.java).convention(mutableMapOf())

  internal val bundles = objects.domainObjectContainer(BundleHandler::class.java)
  internal val autoBundleMavenGroups = objects.property(Boolean::class.java).convention(false)

  init {
    // AppCompatActivity has an implicit reference to ViewModelProvider since it implements
    // HasDefaultViewModelProviderFactory.
    // See https://developer.android.com/reference/androidx/lifecycle/HasDefaultViewModelProviderFactory
    bundle("__appcompat") {
      it.includeDependency("androidx.appcompat:appcompat")
      it.includeDependency("androidx.lifecycle:lifecycle-viewmodel")
    }
    // Firebase / Google services are tightly coupled
    bundle("__firebase") {
      it.includeGroup("com.google.firebase")
      it.includeGroup("com.google.android.gms")
    }
    // With Kotlin plugin 1.4, the stdlib is now applied by default. It makes no sense to warn users
    // about this, even if it is "incorrect." So make all stdlib-related libraries a bundle and call
    // it a day.
    bundle("__kotlin-stdlib") {
      it.include(".*kotlin-stdlib.*")
    }
    // The `@kotlin.test.Test` annotation is provided by the `org.jetbrains.kotlin:kotlin-test-junit5` artifact, but
    // users are expected to declare `org.jetbrains.kotlin:kotlin-test` (or `kotlin("test")`), which is a KMP lib with
    // many variants.
    bundle("__kotlin-test") {
      it.primary("org.jetbrains.kotlin:kotlin-test")
      it.includeDependency("org.jetbrains.kotlin:kotlin-test-junit5")
      it.includeDependency("org.jetbrains.kotlin:kotlin-test-junit")
      it.includeDependency("org.junit.jupiter:junit-jupiter-api")
      it.includeDependency("junit:junit")
    }
    // TODO: cleanup. This rule conflicts with the above rule
    // kotlin-test-junit provides junit, and Kotlin projects expect to declare the former.
//    bundle("__kotlin-test-junit") {
//      it.primary("org.jetbrains.kotlin:kotlin-test-junit")
//      it.includeDependency("junit:junit")
//    }
  }

  internal val explicitSourceSets = objects.setProperty(String::class.java).also {
    it.convention(emptySet())
  }

  /**
   * ```
   * dependencyAnalysis {
   *   structure {
   *     explicitSourceSets() // all source sets
   *     explicitSourceSets("functionalTest") // functionalTest, and not test (for example)
   *     explicitSourceSets("functionalTest", "integrationTest") // functionalTest and integrationTest, and not test
   *   }
   * }
   * ```
   */
  @Suppress("unused") // public API
  public fun explicitSourceSets(vararg sourceSets: String) {
    val set = if (sourceSets.isEmpty()) {
      setOf(EXPLICIT_SOURCE_SETS_ALL)
    } else {
      sourceSets.toSet()
    }

    explicitSourceSets.set(set)
    explicitSourceSets.disallowChanges()
  }

  internal val ignoreKtx = objects.property(Boolean::class.java).also {
    it.convention(false)
  }

  @Suppress("unused") // public API
  public fun ignoreKtx(ignore: Boolean) {
    ignoreKtx.set(ignore)
    ignoreKtx.disallowChanges()
  }

  internal val useParenthesesForGroovy = objects.property(Boolean::class.java).also {
    it.convention(false)
  }

  @Suppress("unused") // public API
  public fun useParenthesesForGroovy(use: Boolean) {
    useParenthesesForGroovy.set(use)
    useParenthesesForGroovy.disallowChanges()
  }

  public fun bundle(name: String, action: Action<BundleHandler>) {
    try {
      bundles.create(name) {
        action.execute(it)
      }
    } catch (e: GradleException) {
      throw wrapException(e)
    }
  }

  /** Automatically create bundles for every dependency group. */
  @Incubating
  public fun autoBundleMavenGroups() {
    // TODO: vararg/list param specifying which groups to trust
    autoBundleMavenGroups.set(true)
  }

  private fun wrapException(e: GradleException) = if (e is InvalidUserDataException)
    GradleException("You must configure this project either at the root or the project level, not both", e)
  else e

  private val includesVersionCatalogEntries = AtomicBoolean(false)

  /** Hydrate dependencies map with version catalog entries. */
  internal fun withVersionCatalogs(project: Project) {
    val catalogs = project.extensions.findByType(VersionCatalogsExtension::class.java) ?: return

    // Only update the version mapping once.
    if (includesVersionCatalogEntries.getAndSet(true)) return

    catalogs.catalogNames.forEach { catalogName ->
      val catalog = catalogs.named(catalogName)
      val identifierMap = catalog.libraryAliases.associateBy { alias ->
        catalog.findLibrary(alias).get().get().module.toString()
      }
      map.putAll(identifierMap.mapValues { (_, identifier) -> "${catalog.name}.$identifier" })
    }
  }

  internal fun serializableBundles(): SerializableBundles = SerializableBundles.of(bundles)

  public class SerializableBundles(
    @get:Input public val rules: Map<String, Set<Regex>>,
    @get:Input public val primaries: Map<String, String>,
  ) : Serializable {

    /** Returns the collection of bundle rules that [coordinates] is a member of. (May be 0 or more.) */
    internal fun matchingBundles(coordinates: Coordinates): Map<String, Set<Regex>> {
      if (rules.isEmpty()) return emptyMap()

      return rules.filter { (_, regexes) ->
        regexes.any { regex ->
          coordinates.matches(regex)
        }
      }
    }

    internal companion object {
      fun of(
        bundles: NamedDomainObjectContainer<BundleHandler>,
      ): SerializableBundles {
        val rules = mutableMapOf<String, Set<Regex>>()
        val primaries = mutableMapOf<String, String>()
        bundles.asMap.forEach { (name, groups) ->
          rules[name] = groups.includes.get()

          val primary = groups.primary.get()
          if (primary.isNotEmpty()) {
            primaries[name] = primary
          }
        }

        return SerializableBundles(rules, primaries)
      }
    }
  }
}
