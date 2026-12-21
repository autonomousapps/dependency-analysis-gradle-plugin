// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.jvm.projects

import com.autonomousapps.AbstractProject
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.Source
import com.autonomousapps.kit.SourceType

import static com.autonomousapps.kit.gradle.dependencies.Dependencies.commonsCollections

final class SarifReportProject extends AbstractProject {

  final GradleProject gradleProject
  private final boolean enableSarif
  private final boolean failOnUnused

  SarifReportProject(boolean enableSarif, boolean failOnUnused = false) {
    this.enableSarif = enableSarif
    this.failOnUnused = failOnUnused
    this.gradleProject = build()
  }

  private GradleProject build() {
    return newGradleProjectBuilder()
      .withRootProject { r ->
        r.withBuildScript { bs ->
          def reportingBlock = enableSarif ? """\
              reporting {
                sarif(true)
              }
          """.stripIndent() : ''
          bs.withGroovy("""\
            dependencyAnalysis {
              ${reportingBlock}
              issues {
                all {
                  onUnusedDependencies {
                    severity('${failOnUnused ? 'fail' : 'warn'}')
                  }
                }
              }
            }""".stripIndent())
        }
      }
      .withSubproject('lib') { s ->
        s.sources = [
          new Source(
            SourceType.JAVA, 'Greeter', 'com/example',
            """\
            package com.example;
            
            public class Greeter {
              public String hello() {
                return "hello";
              }
            }""".stripIndent()
          )
        ]
        s.withBuildScript { bs ->
          bs.plugins = javaLibrary
          bs.dependencies = [
            commonsCollections('implementation'),
          ]
        }
      }
      .write()
  }
}
