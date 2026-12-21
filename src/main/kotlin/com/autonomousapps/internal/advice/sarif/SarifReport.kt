// Copyright (c) 2026. Tony Robalik.
// SPDX-License-Identifier: Apache-2.0
package com.autonomousapps.internal.advice.sarif

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** Minimal SARIF v2.1.0 document model used by the opt-in health reports. */
@JsonClass(generateAdapter = false)
internal data class SarifReport(
  @Json(name = "\$schema")
  val schema: String = SARIF_SCHEMA,
  val version: String = SARIF_VERSION,
  val runs: List<SarifRun>,
) {
  companion object {
    const val SARIF_VERSION = "2.1.0"
    const val SARIF_SCHEMA =
      "https://raw.githubusercontent.com/oasis-tcs/sarif-spec/master/Schemata/sarif-schema-2.1.0.json"
  }
}

@JsonClass(generateAdapter = false)
internal data class SarifRun(
  val tool: SarifTool,
  val results: List<SarifResult>,
)

@JsonClass(generateAdapter = false)
internal data class SarifTool(
  val driver: SarifDriver,
)

@JsonClass(generateAdapter = false)
internal data class SarifDriver(
  val name: String,
  val informationUri: String,
  val version: String,
  val rules: List<SarifReportingDescriptor>,
)

@JsonClass(generateAdapter = false)
internal data class SarifReportingDescriptor(
  val id: String,
  val name: String,
  val shortDescription: SarifMessage,
  val fullDescription: SarifMessage,
  val helpUri: String,
  val defaultConfiguration: SarifReportingConfiguration,
)

@JsonClass(generateAdapter = false)
internal data class SarifReportingConfiguration(
  val level: String,
)

@JsonClass(generateAdapter = false)
internal data class SarifResult(
  val ruleId: String,
  val level: String,
  val message: SarifMessage,
  val locations: List<SarifLocation> = emptyList(),
  val properties: SarifResultProperties,
)

@JsonClass(generateAdapter = false)
internal data class SarifMessage(
  val text: String,
)

@JsonClass(generateAdapter = false)
internal data class SarifLocation(
  val physicalLocation: SarifPhysicalLocation,
)

@JsonClass(generateAdapter = false)
internal data class SarifPhysicalLocation(
  val artifactLocation: SarifArtifactLocation,
)

@JsonClass(generateAdapter = false)
internal data class SarifArtifactLocation(
  val uri: String,
)

/**
 * Structured metadata so CI tools and agents can act on a result without parsing [SarifMessage.text].
 *
 * Null fields are omitted by Moshi.
 */
@JsonClass(generateAdapter = false)
internal data class SarifResultProperties(
  val projectPath: String,
  val adviceType: String,
  val dependencyCoordinates: String? = null,
  val fromConfiguration: String? = null,
  val toConfiguration: String? = null,
  val pluginId: String? = null,
  val className: String? = null,
  val moduleAdviceName: String? = null,
)
