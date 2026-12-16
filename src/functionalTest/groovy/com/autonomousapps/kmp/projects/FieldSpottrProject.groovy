// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp.projects

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.Source
import com.autonomousapps.kit.gradle.kotlin.KotlinNativeTarget
import com.autonomousapps.model.Advice
import com.autonomousapps.model.ProjectAdvice

import static com.autonomousapps.AdviceHelper.actualProjectAdvice
import static com.autonomousapps.AdviceHelper.emptyProjectAdviceFor
import static com.autonomousapps.AdviceHelper.moduleCoordinates
import static com.autonomousapps.AdviceHelper.projectAdviceForDependencies
import static com.autonomousapps.kit.gradle.Dependency.api

final class FieldSpottrProject extends AbstractKmpProject {

  final GradleProject gradleProject

  FieldSpottrProject() {
    super('2.4.21')
    this.gradleProject = build()
  }

  private GradleProject build() {
    return newGradleProjectBuilder(GradleProject.DslKind.KOTLIN)
      .withRootProject { r ->
        r.withBuildScript { bs ->
          bs.plugins(plugins.dependencyAnalysis, plugins.kotlinMultiplatformNoApply, plugins.composeNoApply, plugins.kotlinComposeNoApply, plugins.kotlinSerializationNoApply)
          bs.withKotlin(
            '''\
            dependencyAnalysis {
              structure {
                autoBundleMavenGroups()
              }
            }'''.stripIndent()
          )
        }
      }
      .withSubproject('models') { models ->
        models.sources = modelSources()
        models.withBuildScript { bs ->
          bs.plugins(kmpLibrary + plugins.composeNoVersion + plugins.kotlinComposeNoVersion + plugins.kotlinSerializationNoVersion)
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
            k.iosSimulatorArm64()
            k.sourceSets { sourceSets ->
              sourceSets.commonMain { commonMain ->
                commonMain.dependencies(
                  api('androidx.compose.runtime:runtime:1.13.1'),
                  api('org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2'),
                  api('org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0'),
                )
              }
            }
          }
        }
      }

      .write()
  }

  // TODO
  private static List<Source> modelSources() {
    return [
      /* commonMain */
      Source
        .kotlin(
          '''
            package dev.zacsweers.fieldspottr.data
            
            import androidx.compose.runtime.Immutable
            import kotlinx.collections.immutable.ImmutableList
            import kotlinx.collections.immutable.ImmutableMap
            import kotlinx.collections.immutable.ImmutableSet
            import kotlinx.collections.immutable.persistentSetOf
            import kotlinx.collections.immutable.toImmutableList
            import kotlinx.collections.immutable.toImmutableMap
            import kotlinx.collections.immutable.toImmutableSet
            import kotlinx.serialization.Serializable

            @Serializable
            @Immutable
            data class Areas(
              @Serializable(with = ImmutableListSerializer::class) val entries: ImmutableList<Area>,
              val version: Int = VERSION,
            ) {
              companion object {
                const val VERSION = 5
                val default by lazy { buildDefaultAreas() }
              }
            }
            
            private fun buildDefaultAreas(): Areas {
              TODO()
            }
            
            @Serializable
            @Immutable
            data class Area(
              val areaName: String,
              val displayName: String,
              val csvUrl: String? = null,
              val subtitle: String? = null,
            )
          '''
        )
        .withSourceSet('commonMain')
        .withPath('dev.zacsweers.fieldspottr.data', 'Area')
        .build(),
      Source
        .kotlin(
          '''
            @file:OptIn(SealedSerializationApi::class)

            package dev.zacsweers.fieldspottr.data

            import kotlinx.collections.immutable.ImmutableList
            import kotlinx.collections.immutable.ImmutableMap
            import kotlinx.collections.immutable.ImmutableSet
            import kotlinx.collections.immutable.toPersistentList
            import kotlinx.collections.immutable.toPersistentMap
            import kotlinx.collections.immutable.toPersistentSet
            import kotlinx.serialization.ExperimentalSerializationApi
            import kotlinx.serialization.KSerializer
            import kotlinx.serialization.SealedSerializationApi
            import kotlinx.serialization.builtins.ListSerializer
            import kotlinx.serialization.builtins.MapSerializer
            import kotlinx.serialization.builtins.SetSerializer
            import kotlinx.serialization.descriptors.SerialDescriptor
            import kotlinx.serialization.descriptors.serialDescriptor
            import kotlinx.serialization.encoding.Decoder
            import kotlinx.serialization.encoding.Encoder
            
            @OptIn(ExperimentalSerializationApi::class)
            class ImmutableListSerializer<T>(private val dataSerializer: KSerializer<T>) : KSerializer<ImmutableList<T>> {
              private class PersistentListDescriptor : SerialDescriptor by serialDescriptor<List<String>>() {
                override val serialName: String = "kotlinx.serialization.immutable.ImmutableList"
              }
            
              override val descriptor: SerialDescriptor = PersistentListDescriptor()
            
              override fun serialize(encoder: Encoder, value: ImmutableList<T>) {
                return ListSerializer(dataSerializer).serialize(encoder, value.toList())
              }
            
              override fun deserialize(decoder: Decoder): ImmutableList<T> {
                return ListSerializer(dataSerializer).deserialize(decoder).toPersistentList()
              }
            }
          '''
        )
        .withSourceSet('commonMain')
        .withPath('dev.zacsweers.fieldspottr.data', 'ImmutableCollectionSerializers')
        .build(),
    ]
  }

  /*
   * buildHealth
   */

  Set<ProjectAdvice> actualBuildHealth() {
    return actualProjectAdvice(gradleProject)
  }

  private final Set<Advice> consumerAdvice = [
    // commonMain...
    // ... (default dir) androidx.compose.runtime and kotlinx-coroutines-core
    Advice.ofRemove(moduleCoordinates('androidx.compose.runtime:runtime:1.11.4'), 'commonMainImplementation'),
    Advice.ofAdd(moduleCoordinates('org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0'), 'commonMainApi'),
    // ... (non-standard dir) commons-compress and commons-io
    Advice.ofRemove(moduleCoordinates('org.apache.commons:commons-compress:1.28.0'), 'commonMainImplementation'),
    Advice.ofAdd(moduleCoordinates('commons-io:commons-io:2.20.0'), 'commonMainApi'),
    // ... (generated source) commons-configuration2 and commons-text
    Advice.ofRemove(moduleCoordinates('org.apache.commons:commons-configuration2:2.14.0'), 'commonMainImplementation'),
    Advice.ofAdd(moduleCoordinates('org.apache.commons:commons-text:1.15.0'), 'commonMainImplementation'),

    // commonTest...
    // okhttp and okio
    Advice.ofRemove(moduleCoordinates('com.squareup.okhttp3:okhttp:4.6.0'), 'commonTestImplementation'),
    Advice.ofAdd(moduleCoordinates('com.squareup.okio:okio:2.6.0'), 'commonTestImplementation'),
  ]

  final Set<ProjectAdvice> expectedBuildHealth = [
    emptyProjectAdviceFor(':models'),
//    projectAdviceForDependencies(':models', []),
  ]

  /*
   * fixDependencies
   */

  final String actualBuildscriptContent() {
    return gradleProject.projectDir('consumer').resolve('build.gradle.kts').text.trim()
  }

  final String expectedBuildScriptContent() {
    return '''\
      plugins {
        id("org.jetbrains.kotlin.multiplatform")
        id("com.autonomousapps.dependency-analysis")
      }
      
      kotlin {
        jvm()
        sourceSets {
          commonMain {
            dependencies {
              api("commons-io:commons-io:2.20.0")
              implementation("org.apache.commons:commons-text:1.15.0")
              api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
            }
          }
          commonTest {
            dependencies {
              implementation("com.squareup.okio:okio:2.6.0")
            }
          }
        }
      }'''.stripIndent()
  }
}
