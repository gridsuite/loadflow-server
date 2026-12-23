/**
 * Copyright (c) 2023, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.powsybl.commons.report.ReportNode;
import com.powsybl.iidm.network.*;
import com.powsybl.loadflow.LoadFlow;
import com.powsybl.loadflow.LoadFlowParameters;
import com.powsybl.loadflow.LoadFlowResult;
import com.powsybl.loadflow.LoadFlowRunParameters;
import com.powsybl.network.store.client.NetworkStoreService;
import com.powsybl.network.store.client.PreloadingStrategy;
import com.powsybl.openloadflow.OpenLoadFlowParameters;
import org.gridsuite.computation.loadflow.LoadFlowPostprocessor;
import org.gridsuite.computation.loadflow.LoadFlowPreprocessor;
import org.gridsuite.computation.service.*;
import org.gridsuite.loadflow.server.PropertyServerNameProvider;
import org.gridsuite.loadflow.server.dto.LoadFlowStatus;
import org.gridsuite.loadflow.server.dto.modifications.LoadFlowModificationInfos;
import org.gridsuite.loadflow.server.dto.modifications.TapPositionType;
import org.gridsuite.loadflow.server.dto.parameters.LoadFlowParametersValues;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import static org.gridsuite.loadflow.server.service.LoadFlowService.COMPUTATION_TYPE;

/**
 * @author Anis Touri <anis.touri at rte-france.com>
 */
@Service
public class LoadFlowWorkerService extends AbstractWorkerService<LoadFlowResult, LoadFlowRunContext, LoadFlowParametersValues, LoadFlowResultService> {
    private final LimitReductionService limitReductionService;
    public static final String HEADER_WITH_RATIO_TAP_CHANGERS = "withRatioTapChangers";

    public record ComponentValue(int connectedComponentNum, int synchronousComponentNum, double value) { }

    public record BranchInfos(Country country1, double p1, Country country2, double p2) { }

    public LoadFlowWorkerService(NetworkStoreService networkStoreService, NotificationService notificationService,
                                 ReportService reportService, LoadFlowResultService resultService,
                                 ExecutionService executionService, LoadFlowObserver observer,
                                 ObjectMapper objectMapper, LimitReductionService limitReductionService,
                                 PropertyServerNameProvider propertyServerNameProvider) {
        super(networkStoreService, notificationService, reportService, resultService, executionService, observer, objectMapper, propertyServerNameProvider);
        this.limitReductionService = limitReductionService;
    }

    @Override
    protected String getComputationType() {
        return COMPUTATION_TYPE;
    }

    @Override
    protected LoadFlowResultContext fromMessage(Message<String> message) {
        return LoadFlowResultContext.fromMessage(message, objectMapper);
    }

    @Override
    protected CompletableFuture<LoadFlowResult> getCompletableFuture(LoadFlowRunContext runContext, String provider, UUID resultUuid) {
        LoadFlowParametersValues values = runContext.getParameters();
        LoadFlowParameters params = LoadFlowPreprocessor.prepareParameters(
                values == null ? null : values.getCommonParameters(), values == null ? null : values.getSpecificParameters(), provider);
        String providerName = provider != null ? provider : LoadFlow.find().getName();
        if ("NetworkStore".equals(runContext.getNetwork().getImplementationName()) && "OpenLoadFlow".equals(providerName)) {
            // NetworkStore has no ReferenceTerminals extension adder.
            OpenLoadFlowParameters openLoadFlowParameters = params.getExtension(OpenLoadFlowParameters.class);
            if (openLoadFlowParameters == null) {
                openLoadFlowParameters = OpenLoadFlowParameters.create(params);
            }
            openLoadFlowParameters.setWriteReferenceTerminals(false);
        }
        LoadFlow.Runner runner = LoadFlow.find(provider);
        return runner.runAsync(
                runContext.getNetwork(),
                runContext.getVariantId() != null ? runContext.getVariantId() : VariantManagerConstants.INITIAL_VARIANT_ID,
                new LoadFlowRunParameters().setComputationManager(executionService.getComputationManager()).setParameters(params).setReportNode(runContext.getReportNode())
        );
    }

    @Override
    protected void postRun(LoadFlowRunContext runContext, AtomicReference<ReportNode> rootReportNode, LoadFlowResult result) {
        if (result != null) {
            runContext.setComputedStatus(LoadFlowService.computeLoadFlowStatus(result));
        }
        super.postRun(runContext, rootReportNode, result);
    }

    @Override
    protected PreloadingStrategy getNetworkPreloadingStrategy() {
        return PreloadingStrategy.ALL_COLLECTIONS_NEEDED_FOR_BUS_VIEW;
    }

    @Override
    public void saveResult(Network network, AbstractResultContext<LoadFlowRunContext> resultContext, LoadFlowResult result) {
        LoadFlowModificationInfos loadFlowModificationInfos = handleSolvedValues(network, resultContext.getRunContext().isApplySolvedValues());
        LoadFlowRunContext runContext = resultContext.getRunContext();
        var enriched = LoadFlowPostprocessor.process(result, network, runContext.buildParameters(),
                runContext.getParameters().getLimitReduction(),
                LoadFlowParametersService.getLimitReductionsForProvider(runContext.getParameters(), runContext.getProvider(), limitReductionService));
        LoadFlowStatus status = Optional.ofNullable(runContext.getComputedStatus())
                .orElseGet(() -> LoadFlowService.computeLoadFlowStatus(result));
        resultService.insertEnriched(resultContext.getResultUuid(), enriched, status, loadFlowModificationInfos);
        if (result != null && !result.isFailed()) {
            // flush network in the network store
            observer.observe("network.save", resultContext.getRunContext(), () -> networkStoreService.flush(resultContext.getRunContext().getNetwork()));
        }
    }

    private LoadFlowModificationInfos handleSolvedValues(Network network, boolean applySolvedValues) {
        if (!applySolvedValues) {
            return null;
        }
        LoadFlowModificationInfos loadFlowModificationInfos = new LoadFlowModificationInfos();
        handle2WTSolvedValues(network, loadFlowModificationInfos);
        handleSCSolvedValues(network, loadFlowModificationInfos);
        return loadFlowModificationInfos;
    }

    private void handle2WTSolvedValues(Network network, LoadFlowModificationInfos loadFlowModificationInfos) {
        network.getTwoWindingsTransformerStream()
            .forEach(t -> {
                Integer initialRatioTapPosition = handleSolvedTapPosition(t.getOptionalRatioTapChanger());
                if (initialRatioTapPosition != null) {
                    loadFlowModificationInfos.add2WTTapPositionValues(t.getId(), initialRatioTapPosition, t.getRatioTapChanger().getSolvedTapPosition(), TapPositionType.RATIO_TAP);
                }
                Integer initialPhaseTapPosition = handleSolvedTapPosition(t.getOptionalPhaseTapChanger());
                if (initialPhaseTapPosition != null) {
                    loadFlowModificationInfos.add2WTTapPositionValues(t.getId(), initialPhaseTapPosition, t.getPhaseTapChanger().getSolvedTapPosition(), TapPositionType.PHASE_TAP);
                }
            });
    }

    private Integer handleSolvedTapPosition(Optional<? extends TapChanger<?, ?, ?, ?>> tapChanger) {
        Integer initialTapPosition = null;
        boolean isSolvedValuePresent = tapChanger.isPresent() && tapChanger.get().findSolvedTapPosition().isPresent();
        if (isSolvedValuePresent && tapChanger.get().getSolvedTapPosition() != tapChanger.get().getTapPosition()) {
            initialTapPosition = tapChanger.get().getTapPosition();
            tapChanger.get().applySolvedValues();
        }
        return initialTapPosition;
    }

    private void handleSCSolvedValues(Network network, LoadFlowModificationInfos loadFlowModificationInfos) {
        network.getShuntCompensatorStream().forEach(shuntCompensator -> {
            if (shuntCompensator.findSolvedSectionCount().isPresent() && shuntCompensator.getSolvedSectionCount() != shuntCompensator.getSectionCount()) {
                loadFlowModificationInfos.addSCSectionCountValue(shuntCompensator.getId(), shuntCompensator.getSectionCount(), shuntCompensator.getSolvedSectionCount());
                shuntCompensator.applySolvedValues();
            }
        });
    }

    /*
     * Spring Cloud Stream does not allow customizing each consumer within a single listener
     * container (i.e. when concurrency = N)
     *
     * Since we need to customize each consumer individually, we simulate "concurrency = N"
     * by creating N listener containers, each with concurrency = 1.
     *
     * This requires defining one Consumer bean per container, which explains
     * the duplicated methods below.
     */
    @Bean
    public Consumer<Message<String>> consumeRun1() {
        return super.consumeRun();
    }

    @Bean
    public Consumer<Message<String>> consumeRun2() {
        return super.consumeRun();
    }

    @Bean
    public Consumer<Message<String>> consumeRun3() {
        return super.consumeRun();
    }

    @Bean
    public Consumer<Message<String>> consumeRun4() {
        return super.consumeRun();
    }

    @Bean
    @Override
    public Consumer<Message<String>> consumeCancel() {
        return super.consumeCancel();
    }

    @Override
    protected void sendResultMessage(AbstractResultContext<LoadFlowRunContext> resultContext, LoadFlowResult ignoredResult) {
        Map<String, Object> additionalData = new HashMap<>();
        additionalData.put(HEADER_WITH_RATIO_TAP_CHANGERS, resultContext.getRunContext().isWithRatioTapChangers());
        notificationService.sendResultMessage(resultContext.getResultUuid(), resultContext.getRunContext().getReceiver(),
            resultContext.getRunContext().getUserId(), additionalData);
    }

    @Override
    protected void setRunningStatus(UUID resultUuid) {
        resultService.insertStatus(List.of(resultUuid), LoadFlowStatus.RUNNING);
    }

    @Override
    protected boolean canBeCancelled(UUID resultUuid) {
        return resultService.findStatus(resultUuid) == LoadFlowStatus.RUNNING;
    }
}
