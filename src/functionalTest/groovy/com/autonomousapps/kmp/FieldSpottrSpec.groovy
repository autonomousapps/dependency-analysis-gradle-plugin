// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.FieldSpottrProject
import com.autonomousapps.model.Advice
import org.assertj.core.api.Assertions

import static com.autonomousapps.utils.Runner.build
import static com.google.common.truth.Truth.assertThat

final class FieldSpottrSpec extends AbstractKmpSpec {

  def "can analyze complex projects (#gradleVersion AGP #agpVersion)"() {
    given:
    def project = new FieldSpottrProject(agpVersion)
    gradleProject = project.gradleProject

    when: 'buildHealth'
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')
    // TODO(tsr): `reason`

    // We check like this because Truth is producing unreadable results for large lists (I'm probably holding it wrong)
    then: 'buildHealth.dependencyAdvice has expected results'
    def actual = project.actualBuildHealth()
    def expected = project.expectedBuildHealth
    List<Advice> a = actual.collectMany { it.dependencyAdvice }
    List<Advice> b = expected.collectMany { it.dependencyAdvice }
    // assertj is a better assertions library
    Assertions.assertThat(a).containsExactlyInAnyOrder(*b)

    and: 'buildHealth matches too'
    assertThat(actual).containsExactlyElementsIn(expected)

    // TODO(tsr): `fixDependencies`
//    when: 'fixDependencies'
//    build(gradleVersion, gradleProject.rootDir, ':consumer:fixDependencies')
//
//    then: 'fixDependencies has expected results'
//    assertThat(project.actualBuildscriptContent()).isEqualTo(project.expectedBuildScriptContent())

    where:
    [gradleVersion, agpVersion] << gradleAgpMatrix()
  }
}
