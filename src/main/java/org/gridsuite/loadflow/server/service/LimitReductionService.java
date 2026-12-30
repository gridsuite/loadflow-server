/**
 Copyright (c) 2024, RTE (http://www.rte-france.com)
 This Source Code Form is subject to the terms of the Mozilla Public
 License, v. 2.0. If a copy of the MPL was not distributed with this
 file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import lombok.Getter;
import lombok.Setter;
import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;
import org.gridsuite.computation.utils.LimitReductionUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * @author Maissa SOUISSI <maissa.souissi at rte-france.com>
 */
@Setter
@Getter
@Service
@ConfigurationProperties(prefix = "loadflow.default-limit-reductions")
public class LimitReductionService {
    private Set<String> providers;
    private List<LimitReductionsByVoltageLevel.VoltageLevel> voltageLevels;
    private List<LimitReductionsByVoltageLevel.LimitDuration> limitDurations;
    private List<List<Double>> defaultValues;

    public List<LimitReductionsByVoltageLevel> createDefaultLimitReductions() {
        return createLimitReductions(defaultValues);
    }

    public List<LimitReductionsByVoltageLevel> createLimitReductions(List<List<Double>> values) {
        return LimitReductionUtils.createLimitReductions(voltageLevels, limitDurations, values);
    }
}
