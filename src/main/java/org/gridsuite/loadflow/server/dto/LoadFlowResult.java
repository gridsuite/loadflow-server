/**
 * Copyright (c) 2023, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.gridsuite.computation.dto.loadflow.CountryAdequacy;
import org.gridsuite.computation.dto.loadflow.Exchange;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * @author Anis Touri <anis.touri at rte-france.com>
 */
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LoadFlowResult {

    private UUID resultUuid;

    private Instant writeTimeStamp;

    private List<ComponentResult> componentResults;

    private List<CountryAdequacy> countryAdequacies;

    private Map<String, List<Exchange>> exchanges;
}
