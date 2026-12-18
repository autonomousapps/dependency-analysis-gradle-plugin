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

  private final List<Plugin> rootPlugins = plugins.androidKmpRootPlugins +
    plugins.composeNoApply +
    plugins.kotlinComposeNoApply +
    plugins.kotlinSerializationNoApply

  final GradleProject gradleProject

  FieldSpottrProject(agpVersion) {
    super('2.4.21', agpVersion)
    this.gradleProject = build()
  }

  private GradleProject build() {
    return newGradleProjectBuilder(GradleProject.DslKind.KOTLIN)
      .withRootProject { r ->
        r.withBuildScript { bs ->
          bs.plugins(rootPlugins)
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
        generator.sources = generatorSources()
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
      .withSubproject('shared') { shared ->
        shared.sources = sharedSources()
        shared.withBuildScript { bs ->
          // TODO the real script also has sqldelight, aboutLicenses, buildConfig, and metro (& two convention plugins)
          bs.plugins(androidKmpLibrary + plugins.composeNoVersion + plugins.kotlinComposeNoVersion + plugins.kotlinSerializationNoVersion)
          bs.kotlinKmp { k ->
            k.android { a ->
              a.namespace = 'dev.zacsweers.fieldspottr.shared'
              a.compileSdk(37) { sdk ->
                sdk.minorApiLevel = 1
              }
              a.minSdk = 24
              a.androidResources {it.enable = true}
              a.withHostTest {it.includeAndroidResources = true}
            }
            k.jvm { j -> j.mainRun { it.mainClass = 'dev.zacsweers.fieldspottr.MainKt' } }
            k.iosArm64()
            k.iosSimulatorArm64()

            k.sourceSets { sourceSets ->
              sourceSets.commonMain { commonMain ->
                commonMain.dependencies(
                  //api(':data-core'),
                  api('com.mohamedrejeb.calf:calf-ui:0.14.0'),
                  api('com.slack.circuit:circuitx-adaptive:0.40.0'),
                  //implementation(project.dependencies.platform(libs.kotlin.bom)),
                  implementation(':models'),
                  implementation('org.jetbrains.compose.components:components-resources:1.13.0'),
                  implementation('androidx.compose.runtime:runtime-retain:1.13.1'),
                  implementation('com.slack.circuit:circuit-foundation:0.40.0'),
                  implementation('com.slack.circuit:circuit-overlay:0.40.0'),
                  implementation('com.slack.circuit:circuit-serialization:0.40.0'),
                  implementation('com.slack.circuit:circuitx-overlays:0.40.0'),
                  implementation('com.slack.circuit:circuitx-gesture-navigation:0.40.0'),
                  implementation('androidx.datastore:datastore-preferences-core:1.3.0'),
                  implementation('com.squareup.okio:okio:3.18.2'),
                  implementation('org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2'),
                  implementation('org.jetbrains.kotlinx:kotlinx-datetime:0.8.0-0.6.x-compat'),
                  implementation('org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0'),
                  implementation('org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0'),
                  implementation('org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0'),
//                  implementation(libs.sqldelight.async),
//                  implementation(libs.sqldelight.coroutines),
                  implementation('org.jetbrains.compose.material3:material3:1.13.0'),
                  implementation('org.jetbrains.androidx.window:window-core:1.5.1'),
                  implementation('org.jetbrains.compose.material:material-icons-core:1.7.3'),
                  implementation('io.ktor:ktor-client-core:3.6.2'),
//                  implementation(libs.aboutLicenses),
                  implementation('co.touchlab:kermit:2.2.1'),
                )
              }
              sourceSets.commonTest { commonTest ->
                commonTest.dependencies(
//                  implementation(':data-core-testing'),
                  implementation('kotlin("test")'),
                  implementation('com.willowtreeapps.assertk:assertk:0.28.1'),
                  implementation('org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0'),
                  implementation('com.squareup.okio:okio-fakefilesystem:3.18.2'),
                  implementation('app.cash.turbine:turbine:1.2.1'),
                )
              }
              sourceSets.androidMain { androidMain ->
                androidMain.dependencies(
//                  implementation(project.dependencies.platform(libs.kotlin.bom)),
                  implementation('androidx.appcompat:appcompat:1.8.0'),
                  implementation('androidx.activity:activity-compose:1.13.0'),
                  implementation('androidx.core:core-splashscreen:1.2.0'),
                  implementation('androidx.work:work-runtime:2.12.0'),
                  implementation('com.bugsnag:bugsnag-android:6.28.2'),
                  implementation('org.jetbrains.compose.ui:ui-tooling:1.13.0'),
                  implementation('org.jetbrains.compose.ui:ui-tooling-preview:1.13.0'),
                  implementation('org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0'),
                  implementation('io.ktor:ktor-client-okhttp:3.6.2'),
//                  implementation('app.cash.sqldelight:android-driver:2.4.1'),
//                  implementation('com.google.maps.android:maps-compose10.0.0'),
                )
              }
              sourceSets.named("androidHostTest", true) { androidHostTest ->
                androidHostTest.dependencies(
                  implementation('kotlin("test")'),
                  implementation('com.willowtreeapps.assertk:assertk:0.28.1'),
                  implementation('org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0'),
                  implementation('androidx.work:work-testing:2.12.0'),
                  implementation('org.robolectric:robolectric:4.18.1'),
                )
              }
              sourceSets.jvmMain { jvmMain ->
                jvmMain.dependencies(
//                  implementation(project.dependencies.platform(libs.kotlin.bom)),
//                  implementation('compose.desktop.currentOs'), // TODO: deprecated
                  implementation('net.harawata:appdirs:1.5.0'),
                  implementation('io.ktor:ktor-client-okhttp:3.6.2'),
                  implementation('org.slf4j:slf4j-nop:2.0.20'),
//                  implementation('app.cash.sqldelight:sqlite-driver:2.4.1'),
                )
              }
              sourceSets.jvmTest { jvmTest ->
                jvmTest.dependencies(
                  implementation('kotlin("test")'),
                  implementation('com.willowtreeapps.assertk:assertk:0.28.1'),
                  implementation('org.jetbrains.compose.ui:ui-test:1.13.0'),
                  implementation('org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0'),
                  implementation('io.ktor:ktor-client-mock:3.6.2'),
                  implementation('com.squareup.okio:okio-fakefilesystem:3.18.2'),
//                  implementation('app.cash.sqldelight:sqlite-driver:2.4.1'),
                )
              }
              sourceSets.nativeMain { nativeMain ->
//                nativeMain.dependencies(implementation('app.cash.sqldelight:native-driver:2.4.1'))
              }
              sourceSets.iosMain { iosMain ->
                iosMain.dependencies(implementation('io.ktor:ktor-client-darwin:3.6.2'))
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

  /**
   * Source sets:
   * 1. androidHostTest
   * 2. androidMain
   * 3. commonMain
   * 4. commonTest
   * 5. iosMain
   * 6. jvmMain
   * 7. jvmTest
   * 8. nativeMain
   */
  private static List<Source> sharedSources() {
    return [
      Source
        .kotlin(
          '''
            package dev.zacsweers.fieldspottr.data.work
            
            import android.content.Context
            import androidx.work.CoroutineWorker
            import androidx.work.ListenableWorker
            import androidx.work.WorkerFactory
            import androidx.work.WorkerParameters
            
            class OutboxDrainWorker(
              context: Context,
              params: WorkerParameters,
            ) : CoroutineWorker(context, params) {
              override suspend fun doWork(): Result = Result.success()
            }
            
            class OutboxDrainWorkerFactory : WorkerFactory() {
              override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
              ): ListenableWorker? = null
            }
          '''
        )
        .withSourceSet('androidMain')
        .build(),
      Source
        .kotlin(
          '''
            package dev.zacsweers.fieldspottr
            
            import android.app.Application
            import com.bugsnag.android.Bugsnag
            
            class FieldSpottrApplication : Application() {
              override fun onCreate() {
                super.onCreate()
                val isStarted = Bugsnag.isStarted()
              }
            }
          '''
        )
        .withSourceSet('androidMain')
        .build(),
      Source
        .kotlin(
        '''
          package dev.zacsweers.fieldspottr.data.work
          
          import android.content.Context
          import androidx.work.ListenableWorker
          import androidx.work.WorkerFactory
          import androidx.work.WorkerParameters
          import androidx.work.testing.TestListenableWorkerBuilder
          import assertk.assertThat
          import assertk.assertions.isTrue
          import kotlin.test.Test
          import org.junit.runner.RunWith
          import org.robolectric.RobolectricTestRunner
          import org.robolectric.RuntimeEnvironment
          import org.robolectric.annotation.Config
          
          @RunWith(RobolectricTestRunner::class)
          @Config(sdk = [33])
          class OutboxDrainWorkerTest {
            private val context: Context = RuntimeEnvironment.getApplication()
            
            @Test fun test() {
              val worker = TestListenableWorkerBuilder<OutboxDrainWorker>(context)
                .setWorkerFactory(OutboxDrainWorkerFactory())
                .build()
              assertThat(true).isTrue()
            }
          }
        '''
      )
        .withSourceSet('androidHostTest')
        .build(),
//      Source
//        .kotlin(
//          '''
//            package dev.zacsweers.fieldspottr
//
//            import androidx.compose.runtime.Composable
//
//            @Composable fun foo() {}
//          '''
//        )
//        .withPath('dev.zacsweers.fieldspottr', 'Foo')
//        .withSourceSet('commonMain')
//        .build(),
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

  private static final Set<Advice> sharedAdvice = [
    Advice.ofRemove(moduleCoordinates('com.bugsnag:bugsnag-android:6.28.2'), 'androidMainImplementation'),
    Advice.ofAdd(moduleCoordinates('com.bugsnag:bugsnag-android-core:6.28.2'), 'androidMainImplementation')
  ]

  final Set<ProjectAdvice> expectedBuildHealth = [
    projectAdviceForDependencies(':generator', generatorAdvice),
    emptyProjectAdviceFor(':models'),
    projectAdviceForDependencies(':shared', sharedAdvice),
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
