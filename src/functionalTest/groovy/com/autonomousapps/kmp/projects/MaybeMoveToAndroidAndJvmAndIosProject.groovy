// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp.projects

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.Source
import com.autonomousapps.model.Advice
import com.autonomousapps.model.ProjectAdvice

import static com.autonomousapps.AdviceHelper.*
import static com.autonomousapps.kit.gradle.Dependency.implementation

final class MaybeMoveToAndroidAndJvmAndIosProject extends AbstractKmpProject {

  private final List<String> sourceSets
  final GradleProject gradleProject

  MaybeMoveToAndroidAndJvmAndIosProject(agpVersion, List<String> sourceSets) {
    super(KOTLIN_VERSION, agpVersion as String)
    this.sourceSets = sourceSets
    this.gradleProject = build()
  }

  private GradleProject build() {
    return newGradleProjectBuilder()
      .withAndroidKmpLibProject('consumer') { s ->
        s.sources = sourceSets.collect { consumerSource(it) }
        s.withBuildScript { bs ->
          bs.plugins = androidKmpLibrary
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
            k.iosSimulatorArm64()
            k.android { a ->
              a.namespace = 'dagp.consumer'
              a.compileSdk = 33
              a.minSdk = 24
            }
            k.sourceSets { sourceSets ->
              sourceSets.commonMain { commonMain ->
                commonMain.dependencies(implementation(':producer'))
              }
            }
          }
        }
      }
      .withAndroidKmpLibProject('producer') { s ->
        s.sources = producerSources()
        s.withBuildScript { bs ->
          bs.plugins = androidKmpLibrary
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
            k.iosSimulatorArm64()
            k.android { a ->
              a.namespace = 'dagp.producer'
              a.compileSdk = 33
              a.minSdk = 24
            }
          }
        }
      }
      .write()
  }

  private static Source consumerSource(String sourceSet) {
    return Source
      .kotlin(
        """
          package consumer

          import producer.Producer

          class ${sourceSet.capitalize()}Consumer {
            fun consume(): Int = Producer().produce()
          }
        """
      )
      .withPath('consumer', "${sourceSet.capitalize()}Consumer")
      .withSourceSet(sourceSet)
      .build()
  }

  private static List<Source> producerSources() {
    return [
      Source
        .kotlin(
          '''
            package producer

            class Producer {
              fun produce(): Int = 42
            }
          '''
        )
        .withSourceSet('commonMain')
        .build(),
    ]
  }

  Set<ProjectAdvice> actualBuildHealth() {
    return actualProjectAdvice(gradleProject)
  }

  private Set<Advice> consumerAdvice() {
    if (sourceSets.size() == 3) {
      // If all three sources sets are active, then we want to keep the declaration on `commonMain`.
      return []
    } else {
      // If not all three source sets are active, then we want to remove the declaration from `commonMain`, and add new
      // ones to each of the active source sets.
      def producer = projectCoordinates(':producer')
      def remove = Advice.ofRemove(producer, 'commonMainImplementation')
      def add = sourceSets.collect { Advice.ofAdd(producer, "${it}Implementation") }
      return [remove, *add] as Set<Advice>
    }
  }

  Set<ProjectAdvice> expectedBuildHealth() {
    return [
      projectAdviceForDependencies(':consumer', consumerAdvice()),
      emptyProjectAdviceFor(':producer'),
    ]
  }
}
