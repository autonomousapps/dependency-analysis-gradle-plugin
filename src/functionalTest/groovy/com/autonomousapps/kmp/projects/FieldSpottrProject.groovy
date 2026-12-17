// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp.projects

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.Source
import com.autonomousapps.kit.gradle.Plugin
import com.autonomousapps.model.Advice
import com.autonomousapps.model.ProjectAdvice

import static com.autonomousapps.AdviceHelper.actualProjectAdvice
import static com.autonomousapps.AdviceHelper.emptyProjectAdviceFor
import static com.autonomousapps.AdviceHelper.moduleCoordinates
import static com.autonomousapps.AdviceHelper.projectAdviceForDependencies
import static com.autonomousapps.kit.gradle.Dependency.api
import static com.autonomousapps.kit.gradle.Dependency.implementation
import static com.autonomousapps.kit.gradle.Dependency.testImplementation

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

      .withSubproject('generator') { generator ->
        generator.sources = generatorSources() // TODO
        generator.withBuildScript { bs ->
          bs.plugins(kotlin + Plugin.application + plugins.kotlinSerializationNoVersion)
          bs.dependencies(
            implementation(':models'),
            implementation('org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0'),
            implementation('org.jetbrains.kotlinx:kotlinx-datetime:0.8.0-0.6.x-compat'),
            implementation('io.ktor:ktor-client-core:3.6.2'),
            implementation('io.ktor:ktor-client-okhttp:3.6.2'),
            testImplementation('kotlin("test")'),
            testImplementation('com.willowtreeapps.assertk:assertk:0.28.1'),
          )
          bs.withKotlin(
            '''\
              application { mainClass = "dev.zacsweers.fieldspottr.generator.MainKt" }'''.stripIndent()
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

  private static List<Source> generatorSources() {
    return [
      Source
        .kotlin(
          '''
            package dev.zacsweers.fieldspottr.generator
  
            import dev.zacsweers.fieldspottr.data.Area
            import io.ktor.client.HttpClient
            import io.ktor.client.engine.okhttp.OkHttp
            import io.ktor.client.plugins.HttpTimeout
            import kotlinx.serialization.Serializable
            import kotlinx.serialization.json.Json

            @Serializable
            internal data class BbpPier5Source(
              val schemaVersion: Int,
              val id: String,
              val sourcePageUrl: String,
              val imageUrl: String,
              val imagePath: String,
              val imageSha256: String,
              val scheduleYear: Int,
              val validFrom: String,
              val validTo: String,
            )
            
            private val bbpJson = Json {
              ignoreUnknownKeys = false
              prettyPrint = true
              prettyPrintIndent = "  "
              encodeDefaults = true
              explicitNulls = true
            }
            
            internal fun consumerArea(area: Area) {}
            
            internal suspend fun runBbpCommand(args: Array<String>): Boolean {
              val httpClient = HttpClient(OkHttp) {
                install(HttpTimeout) { requestTimeoutMillis = 120_000L }
              }
              return true
            }
          '''
        )
        .withPath('dev.zacsweers.fieldspottr.generator', 'Bbp')
        .build(),
      Source
        .kotlin(
          '''
            package dev.zacsweers.fieldspottr.generator
  
            import kotlinx.coroutines.runBlocking
  
            fun main(args: Array<String>) = runBlocking {
              
            }
          '''
        )
        .withPath('dev.zacsweers.fieldspottr.generator', 'Main')
        .build(),

      /* Tests */
      Source
        .kotlin(
          '''
          package dev.zacsweers.fieldspottr.generator
          
          import assertk.assertThat
          import assertk.assertions.contains
          import assertk.assertions.containsExactly
          import assertk.assertions.hasSize
          import assertk.assertions.isEqualTo
          import assertk.assertions.isFalse
          import assertk.assertions.isNotEqualTo
          import assertk.assertions.isTrue
          import kotlin.test.Test
          
          class BbpTest {
            @Test
            fun `bbp monday schedule expands field 1 split blocks`() {
              assertThat(true).isTrue()
            }
          }
          '''
        )
        .withSourceSet('test')
        .build()
    ]
  }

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

  private static final Set<Advice> generatorAdvice = [
    Advice.ofRemove(moduleCoordinates('org.jetbrains.kotlinx:kotlinx-datetime:0.8.0-0.6.x-compat'), 'implementation'),
    Advice.ofAdd(moduleCoordinates('org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0'), 'implementation')
  ]

  final Set<ProjectAdvice> expectedBuildHealth = [
    projectAdviceForDependencies(':generator', generatorAdvice),
    emptyProjectAdviceFor(':models'),
  ]

  /*
   * fixDependencies
   */

//  final String actualBuildscriptContent() {
//    return gradleProject.projectDir('consumer').resolve('build.gradle.kts').text.trim()
//  }
//
//  final String expectedBuildScriptContent() {
//    return '''\
//      plugins {
//        id("org.jetbrains.kotlin.multiplatform")
//        id("com.autonomousapps.dependency-analysis")
//      }
//
//      kotlin {
//        jvm()
//        sourceSets {
//          commonMain {
//            dependencies {
//              api("commons-io:commons-io:2.20.0")
//              implementation("org.apache.commons:commons-text:1.15.0")
//              api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
//            }
//          }
//          commonTest {
//            dependencies {
//              implementation("com.squareup.okio:okio:2.6.0")
//            }
//          }
//        }
//      }'''.stripIndent()
//  }
}
