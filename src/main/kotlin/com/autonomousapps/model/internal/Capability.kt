// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.model.internal

import com.autonomousapps.internal.unsafeLazy
import com.autonomousapps.internal.utils.LexicographicIterableComparator
import com.autonomousapps.internal.utils.efficient
import com.autonomousapps.internal.utils.mapToOrderedSet
import com.autonomousapps.model.internal.intermediates.producer.Constant
import com.autonomousapps.model.internal.intermediates.producer.ReflectingDependency
import com.autonomousapps.model.internal.intermediates.producer.SimplifiedBinaryClass
import com.squareup.moshi.JsonClass
import dev.zacsweers.moshix.sealed.annotations.TypeLabel

@JsonClass(generateAdapter = false, generator = "sealed:type")
internal sealed class Capability : Comparable<Capability> {
  override fun compareTo(other: Capability): Int = javaClass.simpleName.compareTo(other.javaClass.simpleName)

  /**
   * This is for the JVM world, where sometimes multiple Jar files make up one component.
   * Subclasses implement this to merge details in a useful way.
   * It's implemented in all subclasses for completeness, although some situations might never occur in Android.
   */
  abstract fun merge(other: Capability): Capability
}

@TypeLabel("linter")
@JsonClass(generateAdapter = false)
internal data class AndroidLinterCapability(
  val lintRegistry: String,
  /** True if this dependency contains _only_ an Android lint jar/registry. */
  val isLintJar: Boolean,
) : Capability() {

  override fun merge(other: Capability): Capability {
    return AndroidLinterCapability(lintRegistry, isLintJar && (other as AndroidLinterCapability).isLintJar)
  }
}

@TypeLabel("manifest")
@JsonClass(generateAdapter = false)
internal data class AndroidManifestCapability(
  val componentMap: Map<Component, Set<String>>,
) : Capability() {

  companion object {
    fun newInstance(componentMap: Map<Component, Set<String>>): AndroidManifestCapability {
      return AndroidManifestCapability(componentMap.toSortedMap().efficient())
    }
  }

  enum class Component(val mapKey: String) {
    ACTIVITY("activities"),
    SERVICE("services"),
    RECEIVER("receivers"),
    PROVIDER("providers");

    companion object {
      internal fun of(mapKey: String): Component {
        return entries.find {
          it.mapKey == mapKey
        } ?: error("Could not find Manifest.Component for $mapKey")
      }
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance((componentMap + (other as AndroidManifestCapability).componentMap))
  }
}

@TypeLabel("asset")
@JsonClass(generateAdapter = false)
internal data class AndroidAssetCapability(
  val assets: List<String>,
) : Capability() {

  companion object {
    fun newInstance(assets: List<String>): AndroidAssetCapability {
      return AndroidAssetCapability(assets.sorted().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance((assets + (other as AndroidAssetCapability).assets))
  }
}

@TypeLabel("res")
@JsonClass(generateAdapter = false)
internal data class AndroidResCapability(
  val rImport: String,
  val lines: List<Line>,
) : Capability() {

  companion object {
    fun newInstance(rImport: String, lines: List<Line>): AndroidResCapability {
      return AndroidResCapability(rImport, lines.sorted().efficient())
    }
  }

  @JsonClass(generateAdapter = false)
  data class Line(val type: String, val value: String) : Comparable<Line> {
    override fun compareTo(other: Line): Int = compareBy(Line::type)
      .thenComparing(compareBy(Line::value))
      .compare(this, other)
  }

  override fun merge(other: Capability): Capability {
    return newInstance(
      rImport + (other as AndroidResCapability).rImport, // TODO(tsr): this seems wrong
      (lines + other.lines)
    )
  }
}

@TypeLabel("proc")
@JsonClass(generateAdapter = false)
internal data class AnnotationProcessorCapability(
  val processor: String,
  val supportedAnnotationTypes: Set<String>,
) : Capability() {

  companion object {
    fun newInstance(processor: String, supportedAnnotationTypes: Set<String>): AnnotationProcessorCapability {
      return AnnotationProcessorCapability(processor, supportedAnnotationTypes.toSortedSet().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance(
      processor, // other.processor ?
      (supportedAnnotationTypes + (other as AnnotationProcessorCapability).supportedAnnotationTypes)
    )
  }
}

@TypeLabel("binaryClass")
@JsonClass(generateAdapter = false)
internal data class ClassCapability(
  val simplifiedBinaryClasses: Set<SimplifiedBinaryClass>,
) : Capability() {

  companion object {
    fun newInstance(simplifiedBinaryClasses: Set<SimplifiedBinaryClass>): ClassCapability {
      return ClassCapability(simplifiedBinaryClasses.toSortedSet().efficient())
    }
  }

  val classes by unsafeLazy { simplifiedBinaryClasses.mapToOrderedSet { it.className } }

  override fun merge(other: Capability): Capability {
    return newInstance(
      simplifiedBinaryClasses = (simplifiedBinaryClasses + (other as ClassCapability).simplifiedBinaryClasses).efficient(),
    )
  }
}

@TypeLabel("const")
@JsonClass(generateAdapter = false)
internal data class ConstantCapability(
  /** Map of fully-qualified class names to constant fields. */
  val constants: Map<String, Set<Constant>>,
  /** Kotlin classes with top-level declarations. */
  val ktFiles: Set<KtFile>,
) : Capability() {

  companion object {
    fun newInstance(constants: Map<String, Set<Constant>>, ktFiles: Set<KtFile>): ConstantCapability {
      return ConstantCapability(constants.toSortedMap().efficient(), ktFiles.toSortedSet().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance((constants + (other as ConstantCapability).constants), (ktFiles + other.ktFiles))
  }
}

@TypeLabel("exception")
@JsonClass(generateAdapter = false)
internal data class ExceptionCapability(
  /** Map of class names to the exceptions they handle. Does not include standard Java exceptions. */
  val exceptions: Map<String, Set<String>>,
) : Capability() {

  companion object {
    fun newInstance(exceptions: Map<String, Set<String>>): ExceptionCapability {
      return ExceptionCapability(exceptions.toSortedMap().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance(exceptions + (other as ExceptionCapability).exceptions)
  }
}

@TypeLabel("inferred")
@JsonClass(generateAdapter = false)
internal data class InferredCapability(
  /** True if this dependency contains only annotations. False otherwise. */
  val isAnnotations: Boolean = false,
  /** All reflective accesses _of_ this dependency. May be empty. */
  val reflectiveAccesses: Set<ReflectingDependency.ReflectiveAccess> = emptySet(),
) : Capability() {

  override fun merge(other: Capability): Capability {
    val accesses = reflectiveAccesses + (other as InferredCapability).reflectiveAccesses.toSortedSet().efficient()
    return InferredCapability(
      isAnnotations = isAnnotations || other.isAnnotations,
      reflectiveAccesses = accesses,
    )
  }
}

@TypeLabel("inline")
@JsonClass(generateAdapter = false)
internal data class InlineMemberCapability(
  val inlineMembers: Set<InlineMember>,
) : Capability() {

  companion object {
    fun newInstance(inlineMembers: Set<InlineMember>): InlineMemberCapability {
      return InlineMemberCapability(inlineMembers.toSortedSet().efficient())
    }
  }

  @JsonClass(generateAdapter = false)
  data class InlineMember(
    val className: String,
    val packageName: String,
    val inlineMembers: Set<String>,
  ) : Comparable<InlineMember> {

    companion object {
      fun newInstance(className: String, packageName: String, inlineMembers: Set<String>): InlineMember {
        return InlineMember(
          className = className,
          packageName = packageName,
          inlineMembers = inlineMembers.toSortedSet().efficient(),
        )
      }
    }

    /**
     * Returns the set of import statements most likely to reference the inline functions related to this instance.
     * ```
     * // 1
     * import com.foo.myCoolFunction
     *
     * // 2
     * import com.foo.*
     * ```
     */
    fun candidateImports(): Set<String> {
      // we like sorted sets because they're easier to debug
      val candidateImports = sortedSetOf("$packageName.*")
      return inlineMembers.mapTo(candidateImports) { name -> "$packageName.$name" }
    }

    override fun compareTo(other: InlineMember): Int = compareBy(InlineMember::className)
      .thenBy(InlineMember::packageName)
      .thenBy(LexicographicIterableComparator()) { it.inlineMembers }
      .compare(this, other)
  }

  override fun merge(other: Capability): Capability {
    return newInstance((inlineMembers + (other as InlineMemberCapability).inlineMembers))
  }
}

@TypeLabel("typealias")
@JsonClass(generateAdapter = false)
internal data class TypealiasCapability(
  val typealiases: Set<Typealias>,
) : Capability() {

  companion object {
    fun newInstance(typealiases: Set<Typealias>): TypealiasCapability {
      return TypealiasCapability(typealiases.toSortedSet().efficient())
    }
  }

  @JsonClass(generateAdapter = false)
  data class Typealias(
    /** The actual package visible from the class file. */
    val packageName: String,
    /**
     * From `Metadata.packageName`, visible from the `.kotlin_module` header. E.g., kotlin-test-junit5 has an
     * AnnotationsKt file with this:
     * ```
     * @file:JvmPackageName("kotlin.test.junit5.annotations")
     * package kotlin.test
     *
     * public actual typealias Test = org.junit.jupiter.api.Test
     * ```
     * Which is obviously insane. Nonetheless, this class essentially has two packages. In user code, you would have:
     * ```
     * import kotlin.test.Test
     *
     * class MyTest {
     *   @Test fun test() { ... }
     * }
     * ```
     * So, to detect that `kotlin.test.Test` maps to `kotlin.test.junit5.annotations` (_which is what's in the
     * bytecode_), we keep track of both package names.
     */
    val alternatePackageName: String,
    val typealiases: Set<Alias>,
  ) : Comparable<Typealias> {

    companion object {
      fun newInstance(packageName: String, alternatePackageName: String, typealiases: Set<Alias>): Typealias {
        return Typealias(packageName, alternatePackageName, typealiases.toSortedSet().efficient())
      }
    }

    override fun compareTo(other: Typealias): Int = compareBy(Typealias::packageName)
      .thenBy(LexicographicIterableComparator()) { it.typealiases }
      .compare(this, other)

    @JsonClass(generateAdapter = false)
    data class Alias(
      val name: String,
      val expandedType: String,
    ) : Comparable<Alias> {
      override fun compareTo(other: Alias): Int = compareBy(Alias::name)
        .thenComparing(Alias::expandedType)
        .compare(this, other)
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance((typealiases + (other as TypealiasCapability).typealiases))
  }
}

@TypeLabel("native")
@JsonClass(generateAdapter = false)
internal data class NativeLibCapability(
  val fileNames: Set<String>,
) : Capability() {

  companion object {
    fun newInstance(fileNames: Set<String>): NativeLibCapability {
      return NativeLibCapability(fileNames.toSortedSet().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance((fileNames + (other as NativeLibCapability).fileNames))
  }
}

@TypeLabel("service_loader")
@JsonClass(generateAdapter = false)
internal data class ServiceLoaderCapability(
  val providerFile: String,
  val providerClasses: Set<String>,
) : Capability() {

  companion object {
    fun newInstance(providerFile: String, providerClasses: Set<String>): ServiceLoaderCapability {
      return ServiceLoaderCapability(providerFile, providerClasses.toSortedSet().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance(
      providerFile + (other as ServiceLoaderCapability).providerFile,
      (providerClasses + other.providerClasses),
    )
  }
}

@TypeLabel("security_provider")
@JsonClass(generateAdapter = false)
internal data class SecurityProviderCapability(
  val securityProviders: Set<String>,
) : Capability() {

  companion object {
    fun newInstance(securityProviders: Set<String>): SecurityProviderCapability {
      return SecurityProviderCapability(securityProviders.toSortedSet().efficient())
    }
  }

  override fun merge(other: Capability): Capability {
    return newInstance(
      (securityProviders + (other as SecurityProviderCapability).securityProviders),
    )
  }
}

@TypeLabel("klib")
@JsonClass(generateAdapter = false)
internal data class KlibCapability(
  val uniqueName: String,
  val platformTargets: Set<String>,
  val symbols: Set<String>,
) : Capability() {

  companion object {
    fun newInstance(
      uniqueName: String,
      platformTargets: Set<String>,
      symbols: Set<String>,
    ): KlibCapability {
      return KlibCapability(
        uniqueName = uniqueName,
        platformTargets = platformTargets.toSortedSet().efficient(),
        symbols = symbols.toSortedSet().efficient()
      )
    }
  }

  override fun merge(other: Capability): Capability {
    other as KlibCapability
    return newInstance(
      uniqueName = uniqueName,
      platformTargets = platformTargets + other.platformTargets,
      symbols = symbols + other.symbols,
    )
  }
}
