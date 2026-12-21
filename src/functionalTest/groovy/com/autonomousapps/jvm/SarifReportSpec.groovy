// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.jvm

import com.autonomousapps.internal.OutputPathsKt
import com.autonomousapps.jvm.projects.SarifReportProject

import static com.autonomousapps.utils.Runner.build
import static com.autonomousapps.utils.Runner.buildAndFail
import static com.google.common.truth.Truth.assertThat

final class SarifReportSpec extends AbstractJvmSpec {

  def "buildHealth does not emit SARIF by default (#gradleVersion)"() {
    given:
    def project = new SarifReportProject(false)
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, 'buildHealth')

    then:
    def sarif = gradleProject.findArtifact(':', OutputPathsKt.getBuildHealthSarifPath())
    assertThat(sarif).isNull()

    where:
    gradleVersion << gradleVersions()
  }

  def "opt-in buildHealth writes a SARIF v2.1.0 report (#gradleVersion)"() {
    given:
    def project = new SarifReportProject(true)
    gradleProject = project.gradleProject

    when:
    build(gradleVersion, gradleProject.rootDir, 'buildHealth')

    then:
    def sarifFile = gradleProject.singleArtifact(':', OutputPathsKt.getBuildHealthSarifPath())
    def sarif = sarifFile.asFile.text
    assertThat(sarif).contains('"version": "2.1.0"')
    assertThat(sarif).contains('"name": "dependency-analysis-gradle-plugin"')
    assertThat(sarif).contains('"rules":')
    assertThat(sarif).contains('"id": "DAGP-UnusedDependency"')
    assertThat(sarif).contains('"ruleId": "DAGP-UnusedDependency"')
    assertThat(sarif).contains('"adviceType": "unused"')
    assertThat(sarif).contains('"projectPath": ":lib"')
    assertThat(sarif).contains('org.apache.commons:commons-collections4')
    assertThat(sarif).contains('"uri": "lib/build.gradle"')
    assertThat(sarif).contains('"level": "warning"')

    where:
    gradleVersion << gradleVersions()
  }

  def "opt-in projectHealth writes a SARIF report with fail severity as error (#gradleVersion)"() {
    given:
    def project = new SarifReportProject(true, true)
    gradleProject = project.gradleProject

    when:
    buildAndFail(gradleVersion, gradleProject.rootDir, ':lib:projectHealth')

    then:
    def sarifFile = gradleProject.singleArtifact(':lib', OutputPathsKt.getProjectHealthSarifPath())
    def sarif = sarifFile.asFile.text
    assertThat(sarif).contains('"version": "2.1.0"')
    assertThat(sarif).contains('"rules":')
    assertThat(sarif).contains('"id": "DAGP-UnusedDependency"')
    assertThat(sarif).contains('"ruleId": "DAGP-UnusedDependency"')
    assertThat(sarif).contains('"level": "error"')
    assertThat(sarif).contains('"fromConfiguration": "implementation"')

    where:
    gradleVersion << gradleVersions()
  }
}
