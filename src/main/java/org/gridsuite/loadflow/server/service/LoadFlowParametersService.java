/**
 * Copyright (c) 2024, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.loadflow.server.service;

import com.powsybl.loadflow.LoadFlowParameters;
import lombok.Getter;
import lombok.NonNull;
import org.gridsuite.computation.dto.limitreduction.LimitReductionsByVoltageLevel;
import org.gridsuite.computation.dto.loadflow.PreparedLoadFlowParameters;
import org.gridsuite.loadflow.server.dto.parameters.LoadFlowParametersInfos;
import org.gridsuite.loadflow.server.dto.parameters.LoadFlowParametersValues;
import org.gridsuite.loadflow.server.dto.parameters.ParameterDifference;
import org.gridsuite.loadflow.server.entities.parameters.LoadFlowParametersEntity;
import org.gridsuite.loadflow.server.entities.parameters.LoadFlowSpecificParameterEntity;
import org.gridsuite.loadflow.server.repositories.parameters.LoadFlowParametersRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author Ayoub LABIDI <ayoub.labidi at rte-france.com>
 */
@Service
public class LoadFlowParametersService {

    private static final Float DEFAULT_LIMIT_REDUCTION_VALUE = 0.8f;

    private final LoadFlowParametersRepository loadFlowParametersRepository;

    private final LimitReductionService limitReductionService;

    @Getter
    private final String defaultProvider;

    public LoadFlowParametersService(@NonNull LoadFlowParametersRepository loadFlowParametersRepository,
            @Value("${loadflow.default-provider}") String defaultProvider, @NonNull LimitReductionService limitReductionService) {
        this.loadFlowParametersRepository = loadFlowParametersRepository;
        this.defaultProvider = defaultProvider;
        this.limitReductionService = limitReductionService;
    }

    private Optional<List<LimitReductionsByVoltageLevel>> getLimitReductions(LoadFlowParametersEntity entity) {
        List<List<Double>> limitReductionsValues = entity.toLimitReductionsValues();
        return Optional.of(limitReductionsValues.isEmpty() ? limitReductionService.createDefaultLimitReductions() : limitReductionService.createLimitReductions(limitReductionsValues));
    }

    private Optional<Float> getLimitReductionValue(LoadFlowParametersEntity entity) {
        return Optional.of(entity.getLimitReduction() != null ? entity.getLimitReduction() : DEFAULT_LIMIT_REDUCTION_VALUE);

    }

    private Float getDefaultLimitReductionValue() {
        return DEFAULT_LIMIT_REDUCTION_VALUE;
    }

    public UUID createParameters(LoadFlowParametersInfos parametersInfos) {
        return loadFlowParametersRepository.save(parametersInfos.toEntity()).getId();
    }

    @Transactional(readOnly = true)
    public Optional<LoadFlowParametersInfos> getParameters(UUID parametersUuid, boolean withDifferences, UUID referenceParametersUuid) {
        return loadFlowParametersRepository.findById(parametersUuid)
            .map(this::toLoadFlowParametersInfos)
            .map(parameters -> {
                if (!withDifferences) {
                    return parameters;
                }

                LoadFlowParametersInfos reference = Optional.ofNullable(referenceParametersUuid)
                    .flatMap(loadFlowParametersRepository::findById)
                    .map(this::toLoadFlowParametersInfos)
                    .orElseGet(this::getDefaultParametersValues);
                return computeDifferences(parameters, reference);
            });
    }

    private LoadFlowParametersInfos computeDifferences(LoadFlowParametersInfos parameters,
                                                       LoadFlowParametersInfos reference) {
        Map<String, ParameterDifference> differences = new HashMap<>();
        addDifferences(parameters.getCommonParameters().toMap(),
            reference.getCommonParameters().toMap(), differences);

        String provider = parameters.getProvider();
        Map<String, String> defaults = getSpecificParametersDefaults(provider);

        Map<String, String> values = new HashMap<>(defaults);
        values.putAll(parameters.getSpecificParametersPerProvider()
            .getOrDefault(provider, Collections.emptyMap()));

        Map<String, String> referenceValues = new HashMap<>(defaults);
        referenceValues.putAll(reference.getSpecificParametersPerProvider()
            .getOrDefault(provider, Collections.emptyMap()));

        addDifferences(values, referenceValues, differences);

        if (!differences.isEmpty()) {
            parameters.setParametersDifferences(differences);
        }
        return parameters;
    }

    private Map<String, String> getSpecificParametersDefaults(String provider) {
        Map<String, String> defaults = new HashMap<>();
        LoadFlowService.getSpecificLoadFlowParameters(provider)
            .getOrDefault(provider, Collections.emptyList())
            .forEach(parameter -> defaults.put(
                parameter.getNames().getFirst(),
                parameter.getDefaultValue() == null ? null : String.valueOf(parameter.getDefaultValue())));
        return defaults;
    }

    private void addDifferences(Map<String, ?> values, Map<String, ?> referenceValues,
                               Map<String, ParameterDifference> differences) {
        values.forEach((name, value) -> {
            if (referenceValues.containsKey(name) && !Objects.equals(value, referenceValues.get(name))) {
                differences.put(name, new ParameterDifference(value, referenceValues.get(name)));
            }
        });
    }

    @Transactional(readOnly = true)
    public Optional<LoadFlowParametersValues> getParametersValues(UUID parametersUuid, String provider) {
        return loadFlowParametersRepository.findById(parametersUuid).map(entity -> toLoadFlowParametersValues(provider, entity));
    }

    public LoadFlowParametersValues getParametersValues(UUID parametersUuid) {
        return loadFlowParametersRepository.findById(parametersUuid)
                .map(this::toLoadFlowParametersValues).orElseThrow();
    }

    @Transactional(readOnly = true)
    public Optional<PreparedLoadFlowParameters> getPreparedParameters(UUID parametersUuid, String provider, boolean usePlatformDefaults,
                                                                       Boolean withRatioTapChangers) {
        return loadFlowParametersRepository.findById(parametersUuid).map(entity -> {
            String providerToUse = provider != null ? provider : entity.getProvider() != null ? entity.getProvider() : defaultProvider;
            LoadFlowParametersValues values = toLoadFlowParametersValues(providerToUse, entity);
            LoadFlowParameters parameters = LoadFlowPreprocessor.prepareParameters(
                    values.getCommonParameters(), values.getSpecificParameters(), providerToUse, usePlatformDefaults);
            if (withRatioTapChangers != null) {
                parameters.setTransformerVoltageControlOn(withRatioTapChangers);
            }
            return new PreparedLoadFlowParameters(providerToUse,
                    parameters,
                    values.getLimitReduction(), getLimitReductionsForProvider(values, providerToUse, limitReductionService));
        });
    }

    public static List<LimitReductionsByVoltageLevel> getLimitReductionsForProvider(
            LoadFlowParametersValues values, String provider, LimitReductionService reductionService) {
        return reductionService.getProviders().contains(provider) ? values.getLimitReductions() : null;
    }

    public List<LoadFlowParametersInfos> getAllParameters() {
        return loadFlowParametersRepository.findAll().stream().map(this::toLoadFlowParametersInfos).toList();
    }

    @Transactional
    public void updateParameters(UUID parametersUuid, LoadFlowParametersInfos parametersInfos) {
        LoadFlowParametersEntity loadFlowParametersEntity = loadFlowParametersRepository.findById(parametersUuid).orElseThrow();
        loadFlowParametersEntity.update(parametersInfos);
    }

    @Transactional
    public void resetParameters(UUID parametersUuid) {
        LoadFlowParametersEntity loadFlowParametersEntity = loadFlowParametersRepository.findById(parametersUuid).orElseThrow();
        loadFlowParametersEntity.update(getDefaultParametersValues());
    }

    public void deleteParameters(UUID parametersUuid) {
        loadFlowParametersRepository.deleteById(parametersUuid);
    }

    @Transactional
    public Optional<UUID> duplicateParameters(UUID sourceParametersUuid) {
        return loadFlowParametersRepository.findById(sourceParametersUuid)
                .map(e -> toLoadFlowParametersInfos(e).toEntity())
            .map(loadFlowParametersRepository::save)
            .map(LoadFlowParametersEntity::getId);
    }

    public UUID createDefaultParameters() {
        //default parameters
        LoadFlowParametersInfos defaultParametersInfos = getDefaultParametersValues();
        return createParameters(defaultParametersInfos);
    }

    public LoadFlowParametersInfos getDefaultParametersValues() {
        return LoadFlowParametersInfos.builder()
                .provider(defaultProvider)
                .limitReduction(getDefaultLimitReductionValue())
                .commonParameters(LoadFlowParameters.load())
                .specificParametersPerProvider(Map.of())
                .limitReductions(limitReductionService.createDefaultLimitReductions()).build();
    }

    public List<LimitReductionsByVoltageLevel> getDefaultLimitReductions() {
        return limitReductionService.createDefaultLimitReductions();
    }

    public LoadFlowParameters getDefaultCommonParameters() {
        return LoadFlowParameters.load();
    }

    public LoadFlowParametersInfos toLoadFlowParametersInfos(LoadFlowParametersEntity entity) {
        return LoadFlowParametersInfos.builder()
                .uuid(entity.getId())
                .provider(entity.getProvider())
                .limitReduction(getLimitReductionValue(entity).orElse(null))
                .commonParameters(entity.toLoadFlowParameters())
                .specificParametersPerProvider(entity.getSpecificParameters().stream()
                        .collect(Collectors.groupingBy(LoadFlowSpecificParameterEntity::getProvider,
                                Collectors.toMap(LoadFlowSpecificParameterEntity::getName,
                                        LoadFlowSpecificParameterEntity::getValue))))
                .limitReductions(getLimitReductions(entity).orElse(null))
                .build();
    }

    public LoadFlowParametersValues toLoadFlowParametersValues(LoadFlowParametersEntity entity) {
        return LoadFlowParametersValues.builder()
                .provider(entity.getProvider())
                .limitReduction(getLimitReductionValue(entity).orElse(null))
                .commonParameters(entity.toLoadFlowParameters())
                .specificParameters(entity.getSpecificParameters().stream()
                        .filter(p -> p.getProvider().equalsIgnoreCase(entity.getProvider()))
                        .collect(Collectors.toMap(LoadFlowSpecificParameterEntity::getName,
                                LoadFlowSpecificParameterEntity::getValue)))
                .limitReductions(getLimitReductions(entity).orElse(null))
                .build();
    }

    public LoadFlowParametersValues toLoadFlowParametersValues(String provider, LoadFlowParametersEntity entity) {
        return LoadFlowParametersValues.builder()
                .provider(provider)
                .limitReduction(getLimitReductionValue(entity).orElse(null))
                .commonParameters(entity.toLoadFlowParameters())
                .specificParameters(entity.getSpecificParameters().stream()
                        .filter(p -> p.getProvider().equalsIgnoreCase(provider))
                        .collect(Collectors.toMap(LoadFlowSpecificParameterEntity::getName,
                                LoadFlowSpecificParameterEntity::getValue)))
                .limitReductions(getLimitReductions(entity).orElse(null))
                .build();
    }

    @Transactional(readOnly = true)
    public String getProvider(UUID parametersUuid) {
        return loadFlowParametersRepository.findById(parametersUuid).map(LoadFlowParametersEntity::getProvider).orElseThrow();
    }
}
