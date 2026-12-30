/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import com.powsybl.loadflow.LoadFlowParameters;
import org.gridsuite.computation.dto.loadflow.PreparedLoadFlowParameters;
import org.gridsuite.loadflow.server.entities.parameters.LoadFlowParametersEntity;
import org.gridsuite.loadflow.server.repositories.parameters.LoadFlowParametersRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
@ExtendWith(MockitoExtension.class)
class LoadFlowPreparedParametersTest {
    @Mock
    private LoadFlowParametersRepository parametersRepository;

    @Mock
    private LimitReductionService limitReductionService;

    @Test
    void preservesTransformerVoltageControlInPreparedParameters() {
        UUID parametersUuid = UUID.randomUUID();
        LoadFlowParametersEntity entity = mock(LoadFlowParametersEntity.class);
        LoadFlowParameters commonParameters = LoadFlowParameters.load().setTransformerVoltageControlOn(true);
        when(parametersRepository.findById(parametersUuid)).thenReturn(Optional.of(entity));
        when(entity.getProvider()).thenReturn("provider");
        when(entity.toLoadFlowParameters()).thenReturn(commonParameters);
        when(entity.getSpecificParameters()).thenReturn(List.of());
        when(entity.toLimitReductionsValues()).thenReturn(List.of());
        when(limitReductionService.createDefaultLimitReductions()).thenReturn(List.of());
        when(limitReductionService.getProviders()).thenReturn(Set.of());

        PreparedLoadFlowParameters prepared = new LoadFlowParametersService(parametersRepository, "provider", limitReductionService)
                .getPreparedParameters(parametersUuid, null, true, null).orElseThrow();

        assertThat(prepared.parameters()).isSameAs(commonParameters);
        assertThat(prepared.parameters().isTransformerVoltageControlOn()).isTrue();
    }

    @Test
    void appliesStandaloneRatioTapChangerSettingWhenRequested() {
        UUID parametersUuid = UUID.randomUUID();
        LoadFlowParametersEntity entity = mock(LoadFlowParametersEntity.class);
        LoadFlowParameters commonParameters = LoadFlowParameters.load().setTransformerVoltageControlOn(true);
        when(parametersRepository.findById(parametersUuid)).thenReturn(Optional.of(entity));
        when(entity.getProvider()).thenReturn("provider");
        when(entity.toLoadFlowParameters()).thenReturn(commonParameters);
        when(entity.getSpecificParameters()).thenReturn(List.of());
        when(entity.toLimitReductionsValues()).thenReturn(List.of());
        when(limitReductionService.createDefaultLimitReductions()).thenReturn(List.of());
        when(limitReductionService.getProviders()).thenReturn(Set.of());

        PreparedLoadFlowParameters prepared = new LoadFlowParametersService(parametersRepository, "provider", limitReductionService)
                .getPreparedParameters(parametersUuid, null, true, false).orElseThrow();

        assertThat(prepared.parameters().isTransformerVoltageControlOn()).isFalse();
    }
}
