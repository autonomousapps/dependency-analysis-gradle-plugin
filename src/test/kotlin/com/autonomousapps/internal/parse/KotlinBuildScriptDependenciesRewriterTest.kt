// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.parse

import com.autonomousapps.internal.advice.AdvicePrinter
import com.autonomousapps.internal.advice.DslKind
import com.autonomousapps.internal.utils.intoSet
import com.autonomousapps.model.Advice
import com.autonomousapps.model.Coordinates
import com.autonomousapps.model.GradleVariantIdentification
import com.autonomousapps.model.ProjectCoordinates
import com.autonomousapps.model.internal.ProjectType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

internal class KotlinBuildScriptDependenciesRewriterTest {

  @TempDir
  lateinit var dir: Path

  private fun Path.writeText(text: String): Path = Files.writeString(this, text)
  private fun String.trimmedLines() = lines().map { it.trimEnd() }

  @Nested
  inner class JVM {
    private val projectType = ProjectType.JVM
    private val sourceSetNames = setOf("main", "test")

    @Test fun `can update dependencies`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        import foo
        import bar

        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          api(project(":marvin"))
          testImplementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
              because("life's too short not to")
          }
        }

        println("hello, world!")
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofChange(Coordinates.of(":marvin"), "api", "compileOnly"),
        Advice.ofRemove(Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"), "testImplementation"),
        Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        import foo
        import bar

        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          compileOnly(project(":marvin"))
          runtimeOnly(project(":sad-robot"))
        }

        println("hello, world!")
      """.trimIndent().trimmedLines()
      )
    }

    @Test fun `can update dependencies with typesafe project accessors`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        import foo
        import bar

        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          api(project(":marvin"))
          testImplementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
              because("life's too short not to")
          }
          implementation(projects.foo.`interface`)
        }

        println("hello, world!")
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofChange(Coordinates.of(":marvin"), "api", "compileOnly"),
        Advice.ofRemove(Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"), "testImplementation"),
        Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
        Advice.ofAdd(Coordinates.of(":interface"), "api"),
        Advice.ofChange(Coordinates.of(":foo:interface"), "implementation", "api"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = true,
        )
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        import foo
        import bar

        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          compileOnly(projects.marvin)
          runtimeOnly(projects.sadRobot)
          api(projects.`interface`)
          api(projects.foo.`interface`)
        }

        println("hello, world!")
      """.trimIndent().trimmedLines()
      )
    }

    @Test fun `can update dependencies with dependencyMap`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        import foo
        import bar

        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          api(project(":marvin"))
          api(libs.fordPrefect)
          testImplementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
              because("life's too short not to")
          }
        }

        println("hello, world!")
      """.trimIndent()
      )

      val advice = setOf(
        Advice.ofChange(Coordinates.of(":marvin"), "api", "compileOnly"),
        Advice.ofChange(Coordinates.of("ford:prefect:1.0"), "api", "implementation"),
        Advice.ofRemove(Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"), "testImplementation"),
        Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
        Advice.ofAdd(Coordinates.of("magrathea:asleep:1000000"), "implementation"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          dependencyMap = {
            when (it) {
              ":sad-robot" -> "\":depressed-robot\""
              "magrathea:asleep:1000000" -> "deps.magrathea"
              "ford:prefect" -> "libs.fordPrefect"
              else -> null
            }
          },
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        ),
        reversedDependencyMap = {
          when (it) {
            "\":depressed-robot\"" -> ":sad-robot"
            "deps.magrathea" -> "magrathea:asleep:1000000"
            "libs.fordPrefect" -> "ford:prefect"
            else -> it
          }
        }
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        import foo
        import bar

        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          compileOnly(project(":marvin"))
          implementation(libs.fordPrefect)
          implementation(deps.magrathea)
          runtimeOnly(project(":depressed-robot"))
        }

        println("hello, world!")
      """.trimIndent().trimmedLines()
      )
    }

    @Test fun `ignores buildscript dependencies`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
      import foo
      import bar

      // see https://github.com/dropbox/dropbox-sdk-java/blob/master/build.gradle
      buildscript {
        extra["foo"] = "ba/r"
        fizzle()
        repositories {
          google()
          maven { url = uri("https://plugins.gradle.org/m2/") }
        }
        dependencies {
          classpath("com.github.ben-manes:gradle-versions-plugin:0.27.0")
          classpath(files("gradle/dropbox-pem-converter-plugin"))
        }
      }

      plugins {
        id("foo")
      }

      repositories {
        google()
        mavenCentral()
      }

      apply(plugin = "bar")

      extra["magic"] = 42

      android {
        whatever
      }

      dependencies {
        implementation("heart:of-gold:1.+")
        api(project(":marvin"))
        testImplementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
          because("life's too short not to")
        }
      }

      println("hello, world!")
    """.trimIndent()
      )
      val advice = setOf(
        Advice.ofChange(Coordinates.of(":marvin"), "api", "compileOnly"),
        Advice.ofRemove(Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"), "testImplementation"),
        Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        ),
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
      import foo
      import bar

      // see https://github.com/dropbox/dropbox-sdk-java/blob/master/build.gradle
      buildscript {
        extra["foo"] = "ba/r"
        fizzle()
        repositories {
          google()
          maven { url = uri("https://plugins.gradle.org/m2/") }
        }
        dependencies {
          classpath("com.github.ben-manes:gradle-versions-plugin:0.27.0")
          classpath(files("gradle/dropbox-pem-converter-plugin"))
        }
      }

      plugins {
        id("foo")
      }

      repositories {
        google()
        mavenCentral()
      }

      apply(plugin = "bar")

      extra["magic"] = 42

      android {
        whatever
      }

      dependencies {
        implementation("heart:of-gold:1.+")
        compileOnly(project(":marvin"))
        runtimeOnly(project(":sad-robot"))
      }

      println("hello, world!")
      """.trimIndent().trimmedLines()
      )
    }

    @Test fun `can add dependencies to build script that didn't have a dependencies block`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }
      """.trimIndent()
      )

      val advice = setOf(
        Advice.ofChange(Coordinates.of(":marvin"), "api", "compileOnly"),
        Advice.ofRemove(Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"), "testImplementation"),
        Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        ),
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          runtimeOnly(project(":sad-robot"))
        }
      """.trimIndent().trimmedLines()
      )
    }

    @Test fun `only removes dependencies on expected configuration`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          api(project(":marvin"))
          testImplementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
              because("life's too short not to")
          }
        }

        println("hello, world!")
      """.trimIndent()
      )

      val advice = setOf(
        Advice.ofChange(Coordinates.of(":marvin"), "api", "compileOnly"),
        Advice.ofRemove(Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"), "implementation"),
        Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        ),
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        plugins {
          id("foo")
        }

        repositories {
          google()
          mavenCentral()
        }

        apply(plugin = "bar")

        extra["magic"] = 42

        android {
          whatever
        }

        dependencies {
          implementation("heart:of-gold:1.+")
          compileOnly(project(":marvin"))
          runtimeOnly(project(":sad-robot"))
          testImplementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
              because("life's too short not to")
          }
        }

        println("hello, world!")
      """.trimIndent().trimmedLines()
      )
    }

    @Test fun `can parse complex dependencies`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")

      sourceFile.writeText(
        """
        dependencies {
          if (true) {
            testImplementation("heart:of-gold:1.+") // stay as is
          }
        
          testImplementation("heart:of-gold:1.+")
          devImplementation(group = "io.netty", name = "netty-transport-native-unix-common", classifier = "osx-aarch_64")
        }
        """.trimIndent()
      )

      val advice = setOf(Advice(Coordinates.of("heart:of-gold:1.+"), "testImplementation", "implementation"))
      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        ),
      )

      // Then
      assertThat(parser.rewritten().trim()).isEqualTo(
        """
        dependencies {
          if (true) {
            testImplementation("heart:of-gold:1.+") // stay as is
          }
        
          implementation("heart:of-gold:1.+")
          devImplementation(group = "io.netty", name = "netty-transport-native-unix-common", classifier = "osx-aarch_64")
        }
        """.trimIndent()
      )
    }

    @Test fun `can parse type-safe project accessors`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        dependencies {
          implementation(projects.myModule)
          api(libs.someLibrary)
        }
      """.trimIndent()
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        emptySet(),
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = true,
        )
      )

      // Then
      val result = parser.rewritten()
      assertThat(result).contains("implementation(projects.myModule)")
      assertThat(result).contains("api(libs.someLibrary)")
    }

    @Test fun `should handle type-safe project accessors with parentheses`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        dependencies {
          implementation(projects.myModule)
        }
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofChange(
          coordinates = Coordinates.of(":my-module"),
          fromConfiguration = "implementation",
          toConfiguration = "api"
        )
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = true,
        )
      )

      // Then - should successfully parse and modify
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        dependencies {
          api(projects.myModule)
        }
      """.trimIndent().trimmedLines()
      ).inOrder()
    }

    @Test fun `can remove and update dependencies declared with kotlin() notation`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        dependencies {
          implementation(kotlin("stdlib"))
          api(kotlin("reflect"))
          testImplementation(kotlin("test-junit", "2.4.10"))
          testImplementation(kotlin("test-common"))
        }
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofRemove(Coordinates.of("org.jetbrains.kotlin:kotlin-stdlib:2.4.10"), "implementation"),
        Advice.ofChange(Coordinates.of("org.jetbrains.kotlin:kotlin-reflect:2.4.10"), "api", "implementation"),
        Advice.ofRemove(Coordinates.of("org.jetbrains.kotlin:kotlin-test-junit:2.4.10"), "testImplementation"),
        Advice.ofRemove(Coordinates.of("org.jetbrains.kotlin:kotlin-test-common:2.4.10"), "testImplementation"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        dependencies {
          implementation(kotlin("reflect"))
        }
      """.trimIndent().trimmedLines()
      ).inOrder()
    }

    @Test fun `kotlin() notation only matches kotlin modules`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        dependencies {
          implementation(kotlin("stdlib"))
          implementation("com.example:stdlib:1.0")
        }
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofRemove(Coordinates.of("com.example:stdlib:1.0"), "implementation"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // Then
      assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
        """
        dependencies {
          implementation(kotlin("stdlib"))
        }
      """.trimIndent().trimmedLines()
      ).inOrder()
    }

    @Nested
    inner class Ktfmt {
      @Test fun `can add a single dependency`() {
        // Given
        val sourceFile = dir.resolve("build.gradle.kts")
        sourceFile.writeText(
          """
        plugins {
          id("foo")
        }

        dependencies { implementation(libs.foo.bar) }
      """.trimIndent()
        )
        val advice = setOf(Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"))

        // When
        val parser = KotlinBuildScriptDependenciesRewriter.of(
          projectType,
          sourceSetNames,
          sourceFile,
          advice,
          AdvicePrinter(
            dslKind = DslKind.KOTLIN,
            projectType = projectType,
            useTypesafeProjectAccessors = false,
          )
        )

        // Then
        // nb: there's an extra whitespace at the end of the `dependencies` line and this is necessary for the test to pass
        assertThat(parser.rewritten()).isEqualTo(
          """
        plugins {
          id("foo")
        }

        dependencies { implementation(libs.foo.bar) 
          runtimeOnly(project(":sad-robot"))
        }
      """.trimIndent()
        )
      }

      @Test fun `can add two dependencies`() {
        // Given
        val sourceFile = dir.resolve("build.gradle.kts")
        sourceFile.writeText(
          """
        plugins {
          id("foo")
        }

        dependencies { implementation(libs.foo.bar) }
      """.trimIndent()
        )
        val advice = setOf(
          Advice.ofAdd(Coordinates.of(":sad-robot"), "runtimeOnly"),
          Advice.ofAdd(Coordinates.of(":marvin"), "runtimeOnly"),
        )

        // When
        val parser = KotlinBuildScriptDependenciesRewriter.of(
          projectType,
          sourceSetNames,
          sourceFile,
          advice,
          AdvicePrinter(
            dslKind = DslKind.KOTLIN,
            projectType = projectType,
            useTypesafeProjectAccessors = false,
          )
        )

        // Then
        // nb: there's an extra whitespace at the end of the `dependencies` line and this is necessary for the test to pass
        assertThat(parser.rewritten()).isEqualTo(
          """
        plugins {
          id("foo")
        }

        dependencies { implementation(libs.foo.bar) 
          runtimeOnly(project(":marvin"))
          runtimeOnly(project(":sad-robot"))
        }
      """.trimIndent()
        )
      }
    }

    @Nested
    inner class TestFixtures {
      @Test fun `test fixtures of different dependency`() {
        // Given
        val sourceFile = dir.resolve("build.gradle.kts")
        sourceFile.writeText(
          """
        dependencies {
          implementation("heart:of-gold:1.+")
          implementation(testFixtures(project(":foo")))
        }
      """.trimIndent()
        )

        // When
        val parser = KotlinBuildScriptDependenciesRewriter.of(
          projectType = projectType,
          sourceSetNames = sourceSetNames,
          sourceFile,
          emptySet(),
          AdvicePrinter(
            dslKind = DslKind.KOTLIN,
            projectType = projectType,
            useTypesafeProjectAccessors = false,
          ),
        )

        // Then
        assertThat(parser.rewritten().trimmedLines()).containsExactlyElementsIn(
          """
        dependencies {
          implementation("heart:of-gold:1.+")
          implementation(testFixtures(project(":foo")))
        }
      """.trimIndent().trimmedLines()
        ).inOrder()
      }

      @Test fun `advice to change main visibility, with testFixtures dep on same project`() {
        // Given
        val sourceFile = dir.resolve("build.gradle.kts")
        sourceFile.writeText(
          """
        dependencies {
          implementation(project(":producer"))
          implementation(testFixtures(project(":producer")))
        }
      """.trimIndent()
        )
        val advice = Advice.ofChange(
          coordinates = ProjectCoordinates(":producer", GradleVariantIdentification.EMPTY),
          fromConfiguration = "implementation",
          toConfiguration = "api",
        ).intoSet()

        // When
        val parser = KotlinBuildScriptDependenciesRewriter.of(
          projectType = projectType,
          sourceSetNames = sourceSetNames,
          file = sourceFile,
          advice = advice,
          advicePrinter = AdvicePrinter(
            dslKind = DslKind.KOTLIN,
            projectType = projectType,
            useTypesafeProjectAccessors = false,
          ),
        )

        // Then
        assertThat(parser.rewritten()).isEqualTo(
          """
        dependencies {
          api(project(":producer"))
          implementation(testFixtures(project(":producer")))
        }
      """.trimIndent()
        )
      }

      @Test fun `advice to change main and testFixtures visibility, with deps on same project`() {
        // Given
        val sourceFile = dir.resolve("build.gradle.kts")
        sourceFile.writeText(
          """
        dependencies {
          implementation(project(":producer"))
          api(testFixtures(project(":producer")))
        }
      """.trimIndent()
        )
        val advice = setOf(
          // Advice for main variant
          Advice.ofChange(
            coordinates = ProjectCoordinates(":producer", GradleVariantIdentification.EMPTY),
            fromConfiguration = "implementation",
            toConfiguration = "api",
          ),
          // Advice for test-fixtures variant
          Advice.ofChange(
            coordinates = ProjectCoordinates(
              ":producer", GradleVariantIdentification(
                capabilities = setOf(":producer${GradleVariantIdentification.TEST_FIXTURES}"),
                attributes = emptyMap(),
              )
            ),
            fromConfiguration = "api",
            toConfiguration = "implementation",
          )
        )

        // When
        val parser = KotlinBuildScriptDependenciesRewriter.of(
          projectType = projectType,
          sourceSetNames = sourceSetNames,
          file = sourceFile,
          advice = advice,
          advicePrinter = AdvicePrinter(
            dslKind = DslKind.KOTLIN,
            projectType = projectType,
            useTypesafeProjectAccessors = false,
          ),
        )

        // Then
        assertThat(parser.rewritten()).isEqualTo(
          """
        dependencies {
          api(project(":producer"))
          implementation(testFixtures(project(":producer")))
        }
      """.trimIndent()
        )
      }
    }
  }

  @Nested
  inner class KMP {
    private val projectType = ProjectType.KMP
    private val sourceSetNames = setOf(
      "commonMain", "commonTest",
      "jvmMain", "jvmTest",
      "androidMain", "androidTest",
    )

    @Test fun `can move dependencies to different source sets`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        plugins {
          id("org.jetbrains.kotlin.multiplatform")
          id("com.autonomousapps.dependency-analysis")
        }
        
        kotlin {
          jvm()
          sourceSets {
            commonMain.dependencies {
              api(project.dependencies.platform("com.squareup.okio:okio-bom:3.16.4"))
              api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
              implementation(project(":producer"))
              implementation("com.squareup.okio:okio:3.16.4")
            }
            commonTest.dependencies {
              implementation(kotlin("test"))
              implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            }
            jvmMain.dependencies {
              api("com.github.ben-manes.caffeine:caffeine:3.2.3")
            }
            jvmTest.dependencies {
              implementation(kotlin("test-junit"))
              implementation("org.assertj:assertj-core:3.27.7")
              implementation("commons-io:commons-io:2.21.0")
            }
          }
        }
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofRemove(Coordinates.of("com.github.ben-manes.caffeine:caffeine:3.2.3"), "jvmMainApi"),
        Advice.ofAdd(Coordinates.of("com.squareup.okhttp3:okhttp:4.6.0"), "commonMainImplementation"),
        Advice.ofChange(Coordinates.of("com.squareup.okio:okio:3.16.4"), "commonMainImplementation", "commonMainApi"),
        Advice.ofChange(
          Coordinates.of("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2"),
          "commonMainApi",
          "jvmMainImplementation"
        ),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        setOf("commonMain", "commonTest", "jvmMain", "jvmTest"),
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // Then
      assertThat(parser.rewritten()).isEqualTo(
        """
        plugins {
          id("org.jetbrains.kotlin.multiplatform")
          id("com.autonomousapps.dependency-analysis")
        }
        
        kotlin {
          jvm()
          sourceSets {
            commonMain.dependencies {
              api(project.dependencies.platform("com.squareup.okio:okio-bom:3.16.4"))
              implementation(project(":producer"))
              api("com.squareup.okio:okio:3.16.4")
              implementation("com.squareup.okhttp3:okhttp:4.6.0")
            }
            commonTest.dependencies {
              implementation(kotlin("test"))
              implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            }
            jvmMain.dependencies {
              implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            }
            jvmTest.dependencies {
              implementation(kotlin("test-junit"))
              implementation("org.assertj:assertj-core:3.27.7")
              implementation("commons-io:commons-io:2.21.0")
            }
          }
        }
        """.trimIndent()
      )
    }

    @Test fun `can remove and move dependencies declared with kotlin() notation`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        kotlin {
          jvm()
          sourceSets {
            commonTest.dependencies {
              implementation(kotlin("test"))
              implementation(kotlin("test-common"))
            }
            jvmTest.dependencies {
              api(kotlin("test-junit"))
            }
          }
        }
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofRemove(Coordinates.of("org.jetbrains.kotlin:kotlin-test-common:2.4.10"), "commonTestImplementation"),
        Advice.ofChange(
          Coordinates.of("org.jetbrains.kotlin:kotlin-test-junit:2.4.10"),
          "jvmTestApi",
          "jvmTestImplementation"
        ),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        setOf("commonMain", "commonTest", "jvmMain", "jvmTest"),
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // Then
      assertThat(parser.rewritten()).isEqualTo(
        """
        kotlin {
          jvm()
          sourceSets {
            commonTest.dependencies {
              implementation(kotlin("test"))
            }
            jvmTest.dependencies {
              implementation(kotlin("test-junit"))
            }
          }
        }
        """.trimIndent()
      )
    }

    @Test fun `can update dependencies`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        plugins {
          id("foo")
        }
        
        kotlin {
          sourceSets {
            commonMain.dependencies {
              implementation("heart:of-gold:1.+")
            }
            commonTest.dependencies {
              implementation(kotlin("test"))
              implementation("pan-galactic:gargle-blaster:2.0-SNAPSHOT") {
                because("life's too short not to")
              }
            }
            jvmMain.dependencies {
              api(project(":marvin"))
            }
          } 
        }
      """.trimIndent()
      )
      val advice = setOf(
        Advice.ofRemove(Coordinates.of("heart:of-gold:1.+"), "commonMainImplementation"),
        Advice.ofChange(
          Coordinates.of("pan-galactic:gargle-blaster:2.0-SNAPSHOT"),
          "commonTestImplementation",
          "commonTestCompileOnly"
        ),
        // add to pre-existing block
        Advice.ofAdd(Coordinates.of(":sad-robot"), "jvmMainRuntimeOnly"),
        // add to new block
        Advice.ofAdd(Coordinates.of("meaning:of-life:42"), "jvmTestImplementation"),
      )

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // TODO(tsr): fixDependencies is removing the `because` clause.
      // Then
      assertThat(parser.rewritten()).isEqualTo(
        """
          plugins {
            id("foo")
          }
          
          kotlin {
            sourceSets {
              commonMain.dependencies {
              }
              commonTest.dependencies {
                implementation(kotlin("test"))
                compileOnly("pan-galactic:gargle-blaster:2.0-SNAPSHOT")
              }
              jvmMain.dependencies {
                api(project(":marvin"))
                runtimeOnly(project(":sad-robot"))
              }
              jvmTest.dependencies {
                implementation("meaning:of-life:42")
              }
            } 
          }
        """.trimIndent()
      )
    }

    // TODO(tsr): what about `sourceSets.dependencies` or just `dependencies`?
    @Test fun `can create kotlin-sourceSets-dependencies block`() {
      // Given
      val sourceFile = dir.resolve("build.gradle.kts")
      sourceFile.writeText(
        """
        |plugins {
        |  id("foo")
        |}
        |
      """.trimMargin()
      )
      val advice = setOf(Advice.ofAdd(Coordinates.of("meaning:of-life:42"), "jvmTestImplementation"))

      // When
      val parser = KotlinBuildScriptDependenciesRewriter.of(
        projectType,
        sourceSetNames,
        sourceFile,
        advice,
        AdvicePrinter(
          dslKind = DslKind.KOTLIN,
          projectType = projectType,
          useTypesafeProjectAccessors = false,
        )
      )

      // Then
      assertThat(parser.rewritten()).isEqualTo(
        """
          |plugins {
          |  id("foo")
          |}
          |
          |kotlin {
          |  sourceSets {
          |    jvmTest.dependencies {
          |      implementation("meaning:of-life:42")
          |    }
          |  }
          |}
          |
        """.trimMargin()
      )
    }

    // TODO(tsr): add test for ktfmt
    //kotlin { sourceSets { jvmTest.dependencies { implementation("meaning:of-life:42") } } }
  }
}
