/*
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import com.powsybl.loadflow.LoadFlowParameters;
import com.powsybl.openloadflow.OpenLoadFlowParameters;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Radouane Khouadri <radouane.khouadri_externe at rte-france.com>
 */
class LoadFlowPreprocessorTest {
    @Test
    void appliesSavedProviderParameters() {
        LoadFlowParameters commonParameters = LoadFlowParameters.load().setTransformerVoltageControlOn(true);

        LoadFlowParameters parameters = LoadFlowPreprocessor.prepareParameters(commonParameters,
                Map.of("plausibleActivePowerLimit", "5000.0"), "OpenLoadFlow");

        assertThat(parameters).isSameAs(commonParameters);
        assertThat(parameters.isTransformerVoltageControlOn()).isTrue();
        assertThat(parameters.getExtension(OpenLoadFlowParameters.class).getPlausibleActivePowerLimit()).isEqualTo(5000.0);
    }

    @Test
    void buildsAFreshProviderExtensionForNativeSecurityAnalysis() {
        LoadFlowParameters commonParameters = new LoadFlowParameters().setTransformerVoltageControlOn(true);
        int providerDefault = new OpenLoadFlowParameters().getMaxNewtonRaphsonIterations();
        OpenLoadFlowParameters.create(commonParameters).setMaxNewtonRaphsonIterations(providerDefault + 1);

        LoadFlowParameters parameters = LoadFlowPreprocessor.prepareParameters(commonParameters,
                Map.of("plausibleActivePowerLimit", "5000.0"), "OpenLoadFlow", false);

        OpenLoadFlowParameters extension = parameters.getExtension(OpenLoadFlowParameters.class);
        assertThat(extension.getMaxNewtonRaphsonIterations()).isEqualTo(providerDefault);
        assertThat(extension.getPlausibleActivePowerLimit()).isEqualTo(5000.0);
        assertThat(parameters.isTransformerVoltageControlOn()).isTrue();
    }

    @Test
    void usesPlatformDefaultsWhenCommonParametersAreMissing() {
        LoadFlowParameters parameters = LoadFlowPreprocessor.prepareParameters(null, null, null);

        assertThat(parameters).usingRecursiveComparison().isEqualTo(LoadFlowParameters.load());
    }
}
