// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle.android

import com.autonomousapps.kit.gradle.kotlin.CompilerJvmTarget
import com.autonomousapps.kit.render.Element
import com.autonomousapps.kit.render.Scribe

/**
 * In an Android KMP library:
 * ```
 * kotlin {
 *   // This block
 *   android {
 *     namespace = "com.example.kmpfirstlib"
 *     compileSdk = 33
 *     minSdk = 24
 *
 *     withJava() // enable java compilation support
 *
 *     // "host" tests are unit tests
 *     withHostTest {
 *       isIncludeAndroidResources = true
 *     }
 *
 *     // instrumented tests
 *     withDeviceTest {
 *       instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
 *       execution = "HOST"
 *     }
 *
 *     compilerOptions.configure {
 *       jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
 *     }
 *   }
 * }
 * ```
 *
 * TODO(tsr): consider renaming this class `AndroidTarget` (breaking change).
 *
 * @see <a href="https://developer.android.com/kotlin/multiplatform/plugin">Android KMP library configuration</a>
 */
public class AndroidLibraryTarget(
  private val namespace: String,
  private val compileSdkSpec: CompileSdk?,
  private val compileSdk: Int?,
  private val minSdk: Int?,
  private val withJava: Boolean,
  private val androidResources: AndroidResources?,
  private val deviceTest: AndroidLibraryDeviceTest?,
  private val hostTest: AndroidLibraryHostTest?,
  private val compilerJvmTarget: CompilerJvmTarget?,
) : Element.Block {

  override val name: String = "android"

  override fun render(scribe: Scribe): String = scribe.block(this) { s ->
    s.line { it.append("namespace = ").appendQuoted(namespace) }

    if (compileSdkSpec != null && compileSdk != null) {
      error("Both 'compileSdkSpec' and 'compileSdk' are non-null. Specify just one.")
    } else if (compileSdkSpec == null && compileSdk == null) {
      error("Both 'compileSdkSpec' and 'compileSdk' are null. Specify just one.")
    }

    if (compileSdkSpec != null) {
      compileSdkSpec.render(s)
    } else {
      s.line { it.append("compileSdk = ").append(compileSdk!!) }
    }

    minSdk?.let { sdk -> s.line { it.append("minSdk = ").append(sdk) } }

    if (withJava) s.line { it.append("withJava()") }

    androidResources?.render(s)
    deviceTest?.render(s)
    hostTest?.render(s)
    compilerJvmTarget?.render(s)
  }

  public class Builder {
    public var namespace: String? = null
    private var compileSdkSpec: CompileSdk.Builder? = null
    public var compileSdk: Int? = null
    public var minSdk: Int? = null
    public var withJava: Boolean = false
    public var compileTarget: Int? = null
    private var androidResourcesBuilder: AndroidResources.Builder? = null

    private var deviceTestBuilder: AndroidLibraryDeviceTest.Builder? = null
    private var hostTestBuilder: AndroidLibraryHostTest.Builder? = null

    @JvmOverloads
    public fun compileSdk(release: Int, block: ((CompileSdk.Builder) -> Unit)? = null) {
      val compileSdkSpec = compileSdkSpec ?: CompileSdk.Builder(release)
      block?.invoke(compileSdkSpec)
      this.compileSdkSpec = compileSdkSpec
    }

    public fun withJava() {
      withJava = true
    }

    public fun androidResources(block: (AndroidResources.Builder) -> Unit) {
      val androidResourcesBuilder = androidResourcesBuilder ?: AndroidResources.Builder()
      block(androidResourcesBuilder)
      this.androidResourcesBuilder = androidResourcesBuilder
    }

    public fun withDeviceTest() {
      deviceTestBuilder = AndroidLibraryDeviceTest.Builder()
    }

    public fun withDeviceTest(block: (AndroidLibraryDeviceTest.Builder) -> Unit) {
      val deviceTestBuilder = deviceTestBuilder ?: AndroidLibraryDeviceTest.Builder()
      block(deviceTestBuilder)
      this.deviceTestBuilder = deviceTestBuilder
    }

    public fun withHostTest() {
      hostTestBuilder = AndroidLibraryHostTest.Builder()
    }

    public fun withHostTest(block: (AndroidLibraryHostTest.Builder) -> Unit) {
      val hostTestBuilder = hostTestBuilder ?: AndroidLibraryHostTest.Builder()
      block(hostTestBuilder)
      this.hostTestBuilder = hostTestBuilder
    }

    public fun build(): AndroidLibraryTarget {
      val namespace = requireNotNull(namespace) { "'namespace' must not be null" }
      val jvmTarget = compileTarget?.let { CompilerJvmTarget(it) }

      return AndroidLibraryTarget(
        namespace = namespace,
        compileSdkSpec = compileSdkSpec?.build(),
        compileSdk = compileSdk,
        minSdk = minSdk,
        withJava = withJava,
        androidResources = androidResourcesBuilder?.build(),
        deviceTest = deviceTestBuilder?.build(),
        hostTest = hostTestBuilder?.build(),
        compilerJvmTarget = jvmTarget,
      )
    }
  }
}
