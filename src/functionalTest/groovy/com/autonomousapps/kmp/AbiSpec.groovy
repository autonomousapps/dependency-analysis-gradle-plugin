// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.AbiProject

import static com.autonomousapps.kit.GradleBuilder.build
import static com.google.common.truth.Truth.assertThat

final class AbiSpec extends AbstractKmpSpec {

  def "a klib does not provide the types that its ABI only references (#gradleVersion)"() {
    given:
    def project = new AbiProject()
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')

    then:
    assertThat(project.actualBuildHealth()).containsExactlyElementsIn(project.expectedBuildHealth)

    where:
    gradleVersion << gradleVersions()
  }
}
