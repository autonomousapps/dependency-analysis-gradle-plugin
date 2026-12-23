// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.MoveToAndroidAndJvmAndIosProject

import static com.autonomousapps.utils.Runner.build
import static com.google.common.truth.Truth.assertThat

final class MoveToAndroidAndJvmAndIosSpec extends AbstractKmpSpec {

  def "moving a commonMain dependency to androidMain also adds it to the other source sets that use it (#sourceSets #gradleVersion AGP #agpVersion)"() {
    given:
    def project = new MoveToAndroidAndJvmAndIosProject(agpVersion, sourceSets)
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')

    then:
    assertThat(project.actualBuildHealth()).containsExactlyElementsIn(project.expectedBuildHealth())

    where:
    [gradleVersion, agpVersion, sourceSets] << gradleAgpMatrix().collectMany { versions ->
      [
        versions + [['androidMain', 'iosMain']],
        versions + [['androidMain', 'iosMain', 'jvmMain']],
      ]
    }
  }
}
