// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.NativeTargetSuffixProject

import static com.autonomousapps.utils.Runner.build
import static com.google.common.truth.Truth.assertThat

final class NativeTargetSuffixSpec extends AbstractKmpSpec {

  def "does not add the #target artifact of a declared dependency (#gradleVersion)"() {
    given:
    def project = new NativeTargetSuffixProject(target)
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')

    then:
    assertThat(project.actualBuildHealth()).containsExactlyElementsIn(project.expectedBuildHealth)

    where:
    [gradleVersion, target] << [gradleVersions(), ['macosArm64', 'iosX64', 'linuxX64']].combinations()
  }
}
