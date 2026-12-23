// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.model.internal.kmp

import com.autonomousapps.internal.utils.LexicographicIterableComparator
import com.autonomousapps.internal.utils.mapNotNullToOrderedSet
import com.autonomousapps.internal.utils.mapToOrderedSet
import com.autonomousapps.internal.utils.mapToSet
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.internal.intermediates.consumer.LocalKlib
import com.autonomousapps.model.internal.intermediates.producer.ExplodedKlib
import org.jetbrains.kotlin.library.abi.*

@OptIn(ExperimentalLibraryAbiReader::class)
internal object KlibExploder {

  fun explode(libraryAbi: LibraryAbi, coordinates: Coordinates): ExplodedKlib {
    return ExplodedKlib(
      coordinates = coordinates,
      uniqueName = libraryAbi.uniqueName,
      platformTargets = platformTargets(libraryAbi),
      symbols = topLevelDeclarations(libraryAbi),
    )
  }

  fun explode(libraryAbi: LibraryAbi, relativePath: String): LocalKlib {
    return LocalKlib(
      relativePath = relativePath,
      uniqueName = libraryAbi.uniqueName,
      platformTargets = platformTargets(libraryAbi),
      symbols = flattenAndExcludeKotlin(klibDeclarations(libraryAbi)),
    )
  }

  private fun platformTargets(libraryAbi: LibraryAbi): Set<String> {
    return libraryAbi.manifest.platformTargets.mapToOrderedSet { target ->
      when (target) {
        is LibraryTarget.Native -> target.name
        is LibraryTarget.WASM -> target.name
      }
    }
  }

  private fun topLevelDeclarations(libraryAbi: LibraryAbi): Set<String> {
    return libraryAbi
      .topLevelDeclarations
      .declarations
      .mapToOrderedSet { it.qualifiedName.fqcn() }
  }

  // This form (mostly!) preserves the structure of the klib. We simplify in the next path for serialization, both to
  // compress the serialized form and to simplify the analysis, which doesn't care about the structure (yet?).
  private fun klibDeclarations(libraryAbi: LibraryAbi): Set<KlibDeclaration> {
    return libraryAbi.topLevelDeclarations.declarations.mapToSet { it.explode() }
  }

  private fun flattenAndExcludeKotlin(declarations: Set<KlibDeclaration>): Set<String> {
    return declarations.asSequence()
      .flatMap(KlibDeclaration::flatten)
      // Exclude things like `kotlin.Any`, which just bloat the final json without contributing to the analysis.
      .filterNot { it.startsWith("kotlin.") }
      .toSortedSet()
  }

  private fun AbiType.findFqcn(): String? {
    // Other options are `Dynamic` (Kotlin/js, not yet supported) and `Error` ("impossible")
    if (this !is AbiType.Simple) return null

    val classifierReference = classifierReference
    if (classifierReference !is AbiClassifierReference.ClassReference) return null

    return classifierReference.className.fqcn()
  }

  private fun AbiType.explode(): KlibType? {
    val fqcn = findFqcn() ?: return null
    // guaranteed to be AbiType.Simple
    val typeArguments = (this as AbiType.Simple).arguments.asSequence()
      .filterIsInstance<AbiTypeArgument.TypeProjection>()
      .mapNotNull { argument -> argument.type.findFqcn() }
      .toSortedSet()

    return KlibType(
      fqcn = fqcn,
      typeArguments = typeArguments,
    )
  }

  private sealed interface KlibDeclaration {
    fun flatten(): Set<String>
  }

  private data class KlibProperty(
    val fqcn: String,
    val types: Set<String>,
    val typeArguments: Set<String>,
  ) : KlibDeclaration, Comparable<KlibProperty> {
    override fun flatten(): Set<String> = sortedSetOf(fqcn).apply {
      addAll(types)
      addAll(typeArguments)
    }

    override fun compareTo(other: KlibProperty): Int {
      return compareBy(KlibProperty::fqcn)
        .thenBy(LexicographicIterableComparator()) { it.types }
        .thenBy(LexicographicIterableComparator()) { it.typeArguments }
        .compare(this, other)
    }
  }

  private data class KlibFunction(
    val name: String,
    val valueParameters: Set<String>,
    val typeArguments: Set<String>,
    val returnType: KlibType?,
  ) : KlibDeclaration, Comparable<KlibFunction> {
    override fun flatten(): Set<String> = sortedSetOf<String>().apply {
      addAll(valueParameters)
      addAll(typeArguments)
      returnType?.flatten()?.let { addAll(it) }
    }

    override fun compareTo(other: KlibFunction): Int {
      return compareBy<KlibFunction, Set<String>>(LexicographicIterableComparator()) { it.valueParameters }
        .thenBy(LexicographicIterableComparator()) { it.typeArguments }
        .thenComparing(compareBy<KlibFunction, KlibType?>(nullsFirst()) { it.returnType })
        .compare(this, other)
    }
  }

  private data class KlibClass(
    val fqcn: String,
    val superTypes: Set<KlibType>,
    val annotations: Set<String>,
    val typeArguments: Set<KlibTypeArgument>,
    val classes: Set<KlibClass>,
    val properties: Set<KlibProperty>,
    val functions: Set<KlibFunction>,
    val enums: Set<KlibEnum>,
  ) : KlibDeclaration, Comparable<KlibClass> {
    override fun flatten(): Set<String> = sortedSetOf(fqcn).apply {
      addAll(superTypes.flatMap(KlibType::flatten))
      // deliberately not including annotations (not part of ABI)
      addAll(typeArguments.flatMap(KlibTypeArgument::args))
      addAll(classes.flatMap(KlibClass::flatten))
      addAll(properties.flatMap(KlibProperty::flatten))
      addAll(functions.flatMap(KlibFunction::flatten))
      addAll(enums.flatMap(KlibEnum::flatten))
    }

    override fun compareTo(other: KlibClass): Int {
      return compareBy(KlibClass::fqcn)
        .thenBy(LexicographicIterableComparator()) { it.superTypes }
        .thenBy(LexicographicIterableComparator()) { it.annotations }
        .thenBy(LexicographicIterableComparator()) { it.typeArguments }
        .thenBy(LexicographicIterableComparator()) { it.classes }
        .thenBy(LexicographicIterableComparator()) { it.properties }
        .thenBy(LexicographicIterableComparator()) { it.functions }
        .thenBy(LexicographicIterableComparator()) { it.enums }
        .compare(this, other)
    }
  }

  private data class KlibEnum(val name: String) : KlibDeclaration, Comparable<KlibEnum> {
    override fun flatten(): Set<String> = setOf(name)
    override fun compareTo(other: KlibEnum): Int = name.compareTo(other.name)
  }

  private data class KlibType(
    val fqcn: String,
    val typeArguments: Set<String>,
  ) : Comparable<KlibType> {
    fun flatten(): Set<String> = sortedSetOf(fqcn).apply {
      addAll(typeArguments)
    }

    override fun compareTo(other: KlibType): Int {
      return compareBy(KlibType::fqcn)
        .thenBy(LexicographicIterableComparator()) { it.typeArguments }
        .compare(this, other)
    }
  }

  private data class KlibValueParameter(
    val parameter: String?,
    val typeArguments: Set<String>,
  )

  private data class KlibTypeArgument(val args: Set<String>) : Comparable<KlibTypeArgument> {
    override fun compareTo(other: KlibTypeArgument): Int {
      return compareBy<KlibTypeArgument, Set<String>>(LexicographicIterableComparator()) { it.args }
        .compare(this, other)
    }
  }

  // This type's `toString()` function uses `/` as the delimiter before `relativeName`.
  private fun AbiQualifiedName.fqcn(): String = "${packageName}.${relativeName}"

  private fun AbiDeclaration.explode(): KlibDeclaration {
    return when (this) {
      is AbiClass -> explode()
      is AbiFunction -> explode()
      is AbiProperty -> explode()
      is AbiEnumEntry -> explode()
    }
  }

  private fun AbiClass.explode(): KlibClass {
    val supers = superTypes.mapNotNullToOrderedSet { it.explode() }
    val typeArguments = typeParameters.mapToOrderedSet { it.explode() }
    // not part of ABI.
    val annotations = annotatedWith().mapToOrderedSet { it.qualifiedName.fqcn() }

    val properties = sortedSetOf<KlibProperty>()
    val functions = sortedSetOf<KlibFunction>()
    val classes = sortedSetOf<KlibClass>()
    val enums = sortedSetOf<KlibEnum>()

    declarations
      .map { declaration -> declaration.explode() }
      .forEach {
        when (it) {
          is KlibProperty -> properties += it
          is KlibFunction -> functions += it
          is KlibClass -> classes += it
          is KlibEnum -> enums += it
        }
      }

    return KlibClass(
      fqcn = qualifiedName.fqcn(),
      superTypes = supers,
      annotations = annotations,
      typeArguments = typeArguments,
      classes = classes,
      properties = properties,
      functions = functions,
      enums = enums,
    )
  }

  private fun AbiValueParameter.explode(): KlibValueParameter {
    val parameter = type.findFqcn()
    val typeArguments = (type as? AbiType.Simple)?.arguments?.asSequence()
      // Ignoring StarProjection as irrelevant for our analysis.
      ?.filterIsInstance<AbiTypeArgument.TypeProjection>()
      ?.mapNotNull { it.type.findFqcn() }
      ?.toSortedSet()
      .orEmpty()

    return KlibValueParameter(
      parameter = parameter,
      typeArguments = typeArguments,
    )
  }

  private fun AbiTypeParameter.explode(): KlibTypeArgument {
    val args = upperBounds.mapNotNullToOrderedSet { upperBound -> upperBound.findFqcn() }
    return KlibTypeArgument(args)
  }

  private fun AbiFunction.explode(): KlibFunction {
    val parameters = sortedSetOf<String>()
    val typeArgs = sortedSetOf<String>()

    valueParameters
      .map { it.explode() }
      .forEach { param ->
        param.parameter?.let { parameters += it }
        typeArgs.addAll(param.typeArguments)
      }

    // more type arguments
    typeParameters
      .map { it.explode() }
      .flatMapTo(typeArgs) { it.args }

    return KlibFunction(
      name = qualifiedName.fqcn(),
      valueParameters = parameters,
      typeArguments = typeArgs,
      returnType = returnType?.explode(),
    )
  }

  private fun AbiProperty.explode(): KlibProperty {
    val qualifiedName = qualifiedName.fqcn()
    val parameters = sortedSetOf<String>()
    val typeArgs = sortedSetOf<String>()

    getter?.valueParameters
      ?.map { it.explode() }
      ?.forEach { param ->
        param.parameter?.let { parameters += it }
        typeArgs.addAll(param.typeArguments)
      }

    getter?.typeParameters
      ?.map { it.explode() }
      ?.flatMapTo(typeArgs) { it.args }

    return KlibProperty(
      fqcn = qualifiedName,
      types = parameters,
      typeArguments = typeArgs,
    )
  }

  private fun AbiEnumEntry.explode(): KlibEnum = KlibEnum(name = qualifiedName.fqcn())
}
