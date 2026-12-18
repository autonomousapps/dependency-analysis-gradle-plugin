// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.kit.gradle.dependencies

import com.autonomousapps.kit.gradle.Plugin

object Plugins {

  @JvmStatic val KOTLIN_VERSION: String = System.getProperty("com.autonomousapps.test.versions.kotlin")
  @JvmStatic val KOTLIN_LATER_VERSION: String = System.getProperty("com.autonomousapps.test.versions.kotlin.later")

  private val provider = PluginProvider(
    kotlinVersion = KOTLIN_VERSION
  )

  @JvmStatic val buildHealth: Plugin = provider.buildHealth

  @JvmStatic val dagpId: String = provider.dagpId
  @JvmStatic val dependencyAnalysis: Plugin = provider.dependencyAnalysis
  @JvmStatic val dependencyAnalysisNoVersion: Plugin = provider.dependencyAnalysisNoVersion

  @JvmStatic val legacyKaptId: String = provider.androidLegacyKaptId
  @JvmStatic val androidApp: Plugin = provider.androidAppNoVersion
  @JvmStatic val androidLib: Plugin = provider.androidLibNoVersion
  @JvmStatic val androidLegacyKaptNoVersion: Plugin = provider.androidLegacyKaptNoVersion
  @JvmStatic val androidKmpLibNoVersion: Plugin = provider.androidKmpLibNoVersion
  @JvmStatic val androidTest: Plugin = provider.androidTestNoVersion

  @JvmStatic val hiltNoApply: Plugin = provider.hiltNoApply
  @JvmStatic val hiltNoVersion: Plugin = provider.hiltNoVersion

  @JvmStatic val kspNoApply: Plugin = provider.kspNoApply
  @JvmStatic val kspNoVersion: Plugin = provider.kspNoVersion

  @JvmStatic val javaTestFixtures: Plugin = provider.javaTestFixtures

  @JvmStatic val kotlinJvm: Plugin = provider.kotlinJvm
  @JvmStatic val kotlinJvmNoApply: Plugin = provider.kotlinJvmNoApply
  @JvmStatic val kotlinAndroidNoVersion: Plugin = provider.kotlinAndroidNoVersion
  @JvmStatic val kotlinJvmNoVersion: Plugin = provider.kotlinJvmNoVersion
  @JvmStatic val kotlinMultiplatformNoVersion: Plugin = provider.kotlinMultiplatformNoVersion
  @JvmStatic val kotlinKaptNoVersion: Plugin = provider.kotlinKaptNoVersion

  @JvmStatic val composeNoApply: Plugin = provider.composeNoApply
  @JvmStatic val composeNoVersion: Plugin = provider.composeNoVersion

  @JvmStatic val kotlinComposeNoApply: Plugin = provider.kotlinComposeNoApply
  @JvmStatic val kotlinComposeNoVersion: Plugin = provider.kotlinComposeNoVersion

  @JvmStatic val kotlinSerializationNoApply: Plugin = provider.kotlinSerializationNoApply
  @JvmStatic val kotlinSerializationNoVersion: Plugin = provider.kotlinSerializationNoVersion

  @JvmStatic val springBoot: Plugin = provider.springBoot
}
