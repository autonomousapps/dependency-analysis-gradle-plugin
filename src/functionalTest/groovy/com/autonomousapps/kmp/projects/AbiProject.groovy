// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp.projects

import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.Source
import com.autonomousapps.model.Advice
import com.autonomousapps.model.ProjectAdvice

import static com.autonomousapps.AdviceHelper.actualProjectAdvice
import static com.autonomousapps.AdviceHelper.emptyProjectAdviceFor
import static com.autonomousapps.AdviceHelper.projectAdviceForDependencies
import static com.autonomousapps.AdviceHelper.projectCoordinates
import static com.autonomousapps.kit.gradle.Dependency.api
import static com.autonomousapps.kit.gradle.Dependency.implementation

final class AbiProject extends AbstractKmpProject {

  final GradleProject gradleProject

  AbiProject() {
    super(KOTLIN_VERSION)
    this.gradleProject = build()
  }

  private GradleProject build() {
    return newGradleProjectBuilder(GradleProject.DslKind.KOTLIN)
      .withRootProject { r ->
        r.withBuildScript { bs ->
          bs.plugins(plugins.dependencyAnalysis, plugins.kotlinMultiplatformNoApply)
        }
      }
      .withSubproject('consumer') { s ->
        s.sources = consumerSources()
        s.withBuildScript { bs ->
          bs.plugins(kmpLibrary)
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
            k.sourceSets { sourceSets ->
              sourceSets.commonMain { commonMain ->
                commonMain.dependencies(
                  api(':types'),
                  implementation(':producer'),
                )
              }
            }
          }
        }
      }
      .withSubproject('consumer-member') { s ->
        s.sources = memberConsumerSources()
        s.withBuildScript { bs ->
          bs.plugins(kmpLibrary)
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
            k.sourceSets { sourceSets ->
              sourceSets.commonMain { commonMain ->
                commonMain.dependencies(
                  implementation(':producer'),
                )
              }
            }
          }
        }
      }
      .withSubproject('producer') { s ->
        s.sources = producerSources()
        s.withBuildScript { bs ->
          bs.plugins(kmpLibrary)
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
            k.sourceSets { sourceSets ->
              sourceSets.commonMain { commonMain ->
                commonMain.dependencies(api(':types'))
              }
            }
          }
        }
      }
      .withSubproject('types') { s ->
        s.sources = typesSources()
        s.withBuildScript { bs ->
          bs.plugins(kmpLibrary)
          bs.kotlinKmp { k ->
            k.jvm()
            k.iosArm64()
          }
        }
      }
      .write()
  }

  private static List<Source> consumerSources() {
    return [
      Source
        .kotlin(
          '''
            package consumer

            import producer.Producer
            import types.Token

            class Consumer {
              fun consume(token: Token) {
                Producer().produce(token)
              }
            }
          '''
        )
        .withSourceSet('commonMain')
        .build(),
    ]
  }

  private static List<Source> memberConsumerSources() {
    return [
      Source
        .kotlin(
          '''
            package consumer.member

            import producer.publicProperty
            import producer.publicFun

            class MemberConsumer {
              fun consume() {
                val magic = publicProperty
                publicFun()
              }
            }
          '''
        )
        .withSourceSet('commonMain')
        .build(),
    ]
  }

  private static List<Source> producerSources() {
    return [
      Source
        .kotlin(
          '''
            package producer

            import types.Token

            class Producer {
              fun produce(token: Token) {}
            }
            
            private val privateProperty = "private"
            val publicProperty = "public"
            
            private fun privateFun(s: String) {}
            fun publicFun() = Token()
          '''
        )
        .withSourceSet('commonMain')
        .build(),
    ]
  }

  private static List<Source> typesSources() {
    return [
      Source
        .kotlin(
          '''
            package types

            class Token
          '''
        )
        .withSourceSet('commonMain')
        .build(),
    ]
  }

  Set<ProjectAdvice> actualBuildHealth() {
    return actualProjectAdvice(gradleProject)
  }

  private static final Set<Advice> consumerMemberAdvice = [
    // producer's `publicFun` returns a `Token`, so that is used at the implementation level.
    Advice.ofAdd(projectCoordinates(':types'), 'commonMainImplementation')
  ]

  final Set<ProjectAdvice> expectedBuildHealth = [
    emptyProjectAdviceFor(':consumer'),
    projectAdviceForDependencies(':consumer-member', consumerMemberAdvice),
    emptyProjectAdviceFor(':producer'),
    emptyProjectAdviceFor(':types'),
  ]
}
