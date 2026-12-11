/**
 * Copyright (c) 2023, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import com.powsybl.commons.PowsyblException;
import com.powsybl.commons.extensions.Extension;
import com.powsybl.loadflow.LoadFlowParameters;
import com.powsybl.loadflow.LoadFlowProvider;
import lombok.Builder;
import lombok.Getter;
import org.gridsuite.computation.dto.ReportInfos;
import org.gridsuite.computation.service.AbstractComputationRunContext;
import org.gridsuite.loadflow.server.dto.parameters.LoadFlowParametersValues;

import java.util.UUID;

/**
 * @author Anis Touri <anis.touri at rte-france.com>
 */
@Getter
public class LoadFlowRunContext extends AbstractComputationRunContext<LoadFlowParametersValues> {
    private final UUID parametersUuid;
    private final boolean withRatioTapChangers;
    private final boolean applySolvedValues;
    private final UUID resultUuid;

    public LoadFlowParameters buildParameters() {
        LoadFlowParameters params = getParameters() == null || getParameters().getCommonParameters() == null ?
                LoadFlowParameters.load() : getParameters().getCommonParameters();
        if (getParameters() == null || getParameters().getSpecificParameters() == null || getParameters().getSpecificParameters().isEmpty()) {
            return params; // no specific LF params
        }
        LoadFlowProvider lfProvider = LoadFlowProvider.findAll().stream()
                .filter(p -> p.getName().equals(getProvider()))
                .findFirst().orElseThrow(() -> new PowsyblException("LoadFLow provider not found " + getProvider()));

        Extension<LoadFlowParameters> specificParametersExtension = params.getExtensionByName(getParameterExtensionName(getProvider()));
        if (specificParametersExtension == null) {
            throw new PowsyblException("Cannot add specific loadflow parameters with provider " + getProvider());
        }
        lfProvider.updateSpecificParameters(specificParametersExtension, getParameters().getSpecificParameters());
        return params;
    }

    // TODO: remove this method when powsybl core will fix this issue:
    private String getParameterExtensionName(String providerName) {
        return switch (providerName) {
            case "OpenLoadFlow" -> "open-load-flow-parameters";
            case "DynaFlow" -> "DynaFlowParameters";
            case "Hades" -> "ADNLoadFlowParameters";
            default -> providerName;
        };
    }

    @Builder
    public LoadFlowRunContext(UUID networkUuid, String variantId, String receiver, String provider, ReportInfos reportInfos, String userId,
                              LoadFlowParametersValues parameters, UUID parametersUuid, boolean withRatioTapChangers, boolean applySolvedValues, UUID resultUuid) {
        super(networkUuid, variantId, receiver, reportInfos, userId, provider, parameters);
        this.parametersUuid = parametersUuid;
        this.withRatioTapChangers = withRatioTapChangers;
        this.resultUuid = resultUuid;
        this.applySolvedValues = applySolvedValues;
    }
}
