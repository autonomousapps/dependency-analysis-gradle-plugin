// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kmp

import com.autonomousapps.kmp.projects.MaybeMoveToAndroidAndJvmAndIosProject

import static com.autonomousapps.utils.Runner.build
import static com.google.common.truth.Truth.assertThat

final class MaybeMoveToAndroidAndJvmAndIosSpec extends AbstractKmpSpec {

  // This can be each source set individually, or commonMain if all source sets use it
  def "declare dependencies on the source sets that use it (#sourceSets #gradleVersion AGP #agpVersion)"() {
    given:
    def project = new MaybeMoveToAndroidAndJvmAndIosProject(agpVersion, sourceSets)
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, ':buildHealth')

    then:
    assertThat(project.actualBuildHealth()).containsExactlyElementsIn(project.expectedBuildHealth())

    where:
    // We use this instead of `gradleAgpMatrixPlus()` because the latter will strip all combinations except one when
    // using `-DfuncTest.quick`. We don't mind running just one *version* combo, but we *do* want to test the other
    // variations even with quick set.
    [gradleVersion, agpVersion, sourceSets] << gradleAgpMatrix().collectMany { versions ->
      [
        versions + [['androidMain', 'jvmMain']],
        versions + [['androidMain', 'iosMain']],
        versions + [['jvmMain', 'iosMain']],
        versions + [['androidMain', 'iosMain', 'jvmMain']],
      ]
    }
  }
}
