/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server;

import com.powsybl.loadflow.LoadFlowParameters;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;
import org.gridsuite.computation.dto.loadflow.PreparedLoadFlowParameters;
import org.gridsuite.loadflow.server.dto.parameters.LoadFlowParametersInfos;
import org.gridsuite.loadflow.server.dto.parameters.LoadFlowParametersValues;
import org.gridsuite.loadflow.server.service.LoadFlowParametersService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * @author Ayoub LABIDI <ayoub.labidi at rte-france.com>
 */
@RestController
@RequestMapping(value = "/" + LoadFlowApi.API_VERSION + "/parameters")
@Tag(name = "LoadFlow parameters")
public class LoadFlowParametersController {

    private final LoadFlowParametersService parametersService;

    public LoadFlowParametersController(LoadFlowParametersService parametersService) {
        this.parametersService = parametersService;
    }

    @PostMapping(value = "", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create parameters")
    @ApiResponse(responseCode = "200", description = "parameters were created")
    public ResponseEntity<UUID> createParameters(
            @RequestBody LoadFlowParametersInfos parametersInfos) {
        return ResponseEntity.ok(parametersService.createParameters(parametersInfos));
    }

    @GetMapping(value = "/default-limit-reductions", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get default limit reductions")
    @ApiResponses(value = {@ApiResponse(responseCode = "200", description = "The default limit reductions")})
    public ResponseEntity<List<LimitReductionsByVoltageLevel>> getDefaultLimitReductions() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(parametersService.getDefaultLimitReductions());
    }

    @PostMapping(value = "/default")
    @Operation(summary = "Create default parameters")
    @ApiResponse(responseCode = "200", description = "Default parameters were created")
    public ResponseEntity<UUID> createDefaultParameters() {
        return ResponseEntity.ok(parametersService.createDefaultParameters());
    }

    @GetMapping(value = "/default-values", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get default common parameters")
    @ApiResponse(responseCode = "200", description = "The default common parameters")
    public ResponseEntity<LoadFlowParameters> getDefaultCommonParameters() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(parametersService.getDefaultCommonParameters());
    }

    @GetMapping(value = "/default-provider", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Get the default provider")
    @ApiResponse(responseCode = "200", description = "The default provider")
    public ResponseEntity<String> getDefaultProvider() {
        return ResponseEntity.ok().body(parametersService.getDefaultProvider());
    }

    @PostMapping(value = "/{uuid}/duplicate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Duplicate parameters")
    @ApiResponse(responseCode = "200", description = "parameters were duplicated")
    public ResponseEntity<UUID> duplicateParameters(
            @Parameter(description = "source parameters UUID") @PathVariable("uuid") UUID sourceParametersUuid) {
        return ResponseEntity.of(parametersService.duplicateParameters(sourceParametersUuid));
    }

    @GetMapping(value = "/{uuid}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get parameters")
    @ApiResponse(responseCode = "200", description = "parameters were returned")
    @ApiResponse(responseCode = "404", description = "parameters were not found")
    public ResponseEntity<LoadFlowParametersInfos> getParameters(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid,
            @Parameter(description = "with differences") @RequestParam(name = "withDifferences", required = false, defaultValue = "false") boolean withDifferences,
            @Parameter(description = "reference parameters UUID") @RequestParam(name = "referenceUuid", required = false) UUID referenceParametersUuid) {
        return ResponseEntity.of(parametersService.getParameters(parametersUuid, withDifferences, referenceParametersUuid));
    }

    @GetMapping(value = "/{uuid}/values", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get parameters for a given provider")
    @ApiResponse(responseCode = "200", description = "parameters were returned")
    @ApiResponse(responseCode = "404", description = "parameters were not found")
    public ResponseEntity<LoadFlowParametersValues> getParameters(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid,
            @Parameter(description = "provider name") @RequestParam("provider") String provider) {
        return ResponseEntity.of(parametersService.getParametersValues(parametersUuid, provider));
    }

    @GetMapping(value = "/{uuid}/prepared", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get calculation ready parameters")
    @ApiResponse(responseCode = "200", description = "Prepared parameters were returned")
    @ApiResponse(responseCode = "404", description = "Parameters were not found")
    public ResponseEntity<PreparedLoadFlowParameters> getPreparedParameters(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid,
            @Parameter(description = "provider name") @RequestParam(name = "provider", required = false) String provider,
            @Parameter(description = "Use platform defaults as the base for saved provider settings")
            @RequestParam(name = "usePlatformDefaults", defaultValue = "true") boolean usePlatformDefaults,
            @Parameter(description = "Standalone load flow transformer voltage control setting")
            @RequestParam(name = "withRatioTapChangers", required = false) Boolean withRatioTapChangers) {
        return ResponseEntity.of(parametersService.getPreparedParameters(parametersUuid, provider, usePlatformDefaults, withRatioTapChangers));
    }

    @PutMapping(value = "/{uuid}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update parameters")
    @ApiResponse(responseCode = "200", description = "parameters were updated")
    public ResponseEntity<Void> updateParameters(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid,
            @RequestBody LoadFlowParametersInfos parametersInfos) {
        parametersService.updateParameters(parametersUuid, parametersInfos);
        return ResponseEntity.ok().build();
    }

    @PutMapping(value = "/{uuid}/reset")
    @Operation(summary = "Reset parameters to default values")
    @ApiResponse(responseCode = "200", description = "parameters were reset")
    public ResponseEntity<Void> resetParameters(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid) {
        parametersService.resetParameters(parametersUuid);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping(value = "/{uuid}")
    @Operation(summary = "Delete parameters")
    @ApiResponse(responseCode = "200", description = "parameters were deleted")
    public ResponseEntity<Void> deleteParameters(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid) {
        parametersService.deleteParameters(parametersUuid);
        return ResponseEntity.ok().build();
    }

    @GetMapping(value = "/{uuid}/provider")
    @Operation(summary = "Get the provider")
    @ApiResponse(responseCode = "200", description = "provider were returned")
    public ResponseEntity<String> getProvider(
            @Parameter(description = "parameters UUID") @PathVariable("uuid") UUID parametersUuid) {
        return ResponseEntity.ok().body(parametersService.getProvider(parametersUuid));
    }
}
