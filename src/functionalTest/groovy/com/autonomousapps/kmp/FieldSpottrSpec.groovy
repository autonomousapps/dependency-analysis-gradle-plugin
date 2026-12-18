// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.FieldSpottrProject
import spock.lang.PendingFeature

import static com.autonomousapps.utils.Runner.build
import static com.google.common.truth.Truth.assertThat

final class FieldSpottrSpec extends AbstractKmpSpec {

  // TODO: update names
  @PendingFeature
  def "can analyze the fieldspottr project (#gradleVersion AGP #agpVersion)"() {
    given:
    def project = new FieldSpottrProject(agpVersion)
    gradleProject = project.gradleProject

    when: 'buildHealth'
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')//, '--rerun-tasks')//, ':shared:reason', '--id', 'androidx.compose.runtime:runtime-android:')
//    build(gradleVersion, gradleProject.rootDir, ':shared:computeAdvice', '--rerun-tasks')//, ':shared:reason', '--id', 'androidx.compose.runtime:runtime-android:')

    then: 'buildHealth has expected results'
    assertThat(project.actualBuildHealth()).containsExactlyElementsIn(project.expectedBuildHealth)

    // TODO: fixDependencies
//    when: 'fixDependencies'
//    build(gradleVersion, gradleProject.rootDir, ':consumer:fixDependencies')
//
//    then: 'fixDependencies has expected results'
//    assertThat(project.actualBuildscriptContent()).isEqualTo(project.expectedBuildScriptContent())

    where:
    [gradleVersion, agpVersion] << gradleAgpMatrix()
  }
}
