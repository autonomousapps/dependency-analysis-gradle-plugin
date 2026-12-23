// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.MoveToAndroidAndJvmProject

import static com.autonomousapps.utils.Runner.build
import static com.google.common.truth.Truth.assertThat

final class MoveToAndroidAndJvmSpec extends AbstractKmpSpec {

  def "moving a commonMain dependency to androidMain also adds it to jvmMain when both use it (#gradleVersion AGP #agpVersion)"() {
    given:
    def project = new MoveToAndroidAndJvmProject(agpVersion)
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')

    then:
    assertThat(project.actualBuildHealth()).containsExactlyElementsIn(project.expectedBuildHealth)

    where:
    [gradleVersion, agpVersion] << gradleAgpMatrix()
  }
}
