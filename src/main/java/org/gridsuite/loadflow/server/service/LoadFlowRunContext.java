/**
 * Copyright (c) 2023, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import com.powsybl.loadflow.LoadFlowParameters;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.gridsuite.computation.dto.ReportInfos;
import org.gridsuite.computation.loadflow.LoadFlowPreprocessor;
import org.gridsuite.computation.service.AbstractComputationRunContext;
import org.gridsuite.loadflow.server.dto.LoadFlowStatus;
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
    @Setter
    private LoadFlowStatus computedStatus;

    public LoadFlowParameters buildParameters() {
        return LoadFlowPreprocessor.prepareParameters(
                getParameters() == null ? null : getParameters().getCommonParameters(),
                getParameters() == null ? null : getParameters().getSpecificParameters(),
                getProvider());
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
