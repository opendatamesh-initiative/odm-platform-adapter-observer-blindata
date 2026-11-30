package org.opendatamesh.platform.up.metaservice.blindata.validator;

import org.opendatamesh.platform.up.metaservice.blindata.client.odm.OdmPolicyClient;
import org.opendatamesh.platform.up.metaservice.blindata.client.odm.OdmPolicyEngineClient;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyEngineSearchOptions;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyEngineResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyEvaluationEventResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicySearchOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Configuration
public class ValidatorPolicySubscriber {

    private static final Logger log = LoggerFactory.getLogger(ValidatorPolicySubscriber.class);
    private static final List<String> EVALUATION_EVENTS = List.of("DATA_PRODUCT_CREATION", "DATA_PRODUCT_VERSION_CREATION");

    @Value("${blindata.validator.active}")
    private boolean validatorIsActive;
    @Value("${blindata.validator.policyEngine.name}")
    private String policyEngineName;
    @Value("${blindata.validator.policy.name}")
    private String policyName;
    @Value("${blindata.validator.policy.blocking}")
    private boolean isPolicyBlocking;


    @Value("${server.baseUrl}")
    private String baseUrl;

    @Autowired
    private OdmPolicyEngineClient policyEngineClient;

    @Autowired
    private OdmPolicyClient policyClient;

    @PostConstruct
    public void init() {
        if (!validatorIsActive) {
            return;
        }

        Optional<OdmPolicyEngineResource> existingEngine = findPolicyEngine(policyEngineClient);
        OdmPolicyEngineResource policyEngine = existingEngine
                .map(this::updatePolicyEngineIfChanged)
                .orElseGet(() -> createPolicyEngine(policyEngineClient));

        Optional<OdmPolicyResource> existingPolicy = findPolicy(policyEngine);
        if (existingPolicy.isEmpty()) {
            OdmPolicyResource policyResource = new OdmPolicyResource();
            policyResource.setPolicyEngine(policyEngine);
            policyResource.setName(policyName);
            policyResource.setBlockingFlag(isPolicyBlocking);
            policyResource.setEvaluationEvents(buildEvaluationEvents());
            policyClient.createPolicy(policyResource);
            log.info("Created validator policy [{}] with blockingFlag={}", policyName, isPolicyBlocking);
        } else {
            updatePolicyIfChanged(existingPolicy.get(), policyEngine);
        }
    }

    /**
     * Aligns an existing policy with the configuration. Without this, changing
     * blindata.validator.policy.blocking has no effect once the policy has been created.
     * The policy service versions policies: the PUT creates a new last version under the same rootId.
     */
    private void updatePolicyIfChanged(OdmPolicyResource existing, OdmPolicyEngineResource policyEngine) {
        boolean blockingChanged = !Boolean.valueOf(isPolicyBlocking).equals(existing.getBlockingFlag());
        boolean eventsChanged = !eventNames(existing.getEvaluationEvents()).equals(eventNames(buildEvaluationEvents()));
        if (!blockingChanged && !eventsChanged) {
            return;
        }

        Long rootId = existing.getRootId() != null ? existing.getRootId() : existing.getId();
        existing.setId(null);
        existing.setRootId(rootId);
        existing.setPolicyEngine(policyEngine);
        existing.setBlockingFlag(isPolicyBlocking);
        existing.setEvaluationEvents(buildEvaluationEvents());
        policyClient.modifyPolicy(rootId, existing);
        log.info("Updated validator policy [{}] (rootId {}) to blockingFlag={} and evaluation events {}",
                policyName, rootId, isPolicyBlocking, EVALUATION_EVENTS);
    }

    /**
     * Points an existing policy engine to this observer. The policy service sends every evaluation to the
     * engine adapterUrl, which is otherwise set only when the engine is created: after a change of
     * server.baseUrl the evaluations would keep going to the old address.
     */
    private OdmPolicyEngineResource updatePolicyEngineIfChanged(OdmPolicyEngineResource existing) {
        if (baseUrl.equals(existing.getAdapterUrl())) {
            return existing;
        }
        String previousUrl = existing.getAdapterUrl();
        existing.setAdapterUrl(baseUrl);
        OdmPolicyEngineResource updated = policyEngineClient.modifyPolicyEngine(existing.getId(), existing);
        log.info("Updated validator policy engine [{}] adapterUrl from [{}] to [{}]", policyEngineName, previousUrl, baseUrl);
        return updated != null ? updated : existing;
    }

    private List<OdmPolicyEvaluationEventResource> buildEvaluationEvents() {
        return EVALUATION_EVENTS.stream().map(name -> {
            OdmPolicyEvaluationEventResource event = new OdmPolicyEvaluationEventResource();
            event.setEvent(name);
            return event;
        }).collect(Collectors.toList());
    }

    private static Set<String> eventNames(List<OdmPolicyEvaluationEventResource> events) {
        if (events == null) {
            return Set.of();
        }
        return events.stream().map(OdmPolicyEvaluationEventResource::getEvent).collect(Collectors.toSet());
    }

    private Optional<OdmPolicyEngineResource> findPolicyEngine(OdmPolicyEngineClient policyEngineClient) {
        Page<OdmPolicyEngineResource> engines = policyEngineClient.getPolicyEngines(Pageable.ofSize(500), new OdmPolicyEngineSearchOptions());
        return engines.get().filter(engine -> policyEngineName.equals(engine.getName())).findFirst();
    }

    private OdmPolicyEngineResource createPolicyEngine(OdmPolicyEngineClient policyEngineClient) {
        OdmPolicyEngineResource policyEngine = new OdmPolicyEngineResource();
        policyEngine.setName(policyEngineName);
        policyEngine.setDisplayName(policyEngineName);
        policyEngine.setAdapterUrl(baseUrl);
        return policyEngineClient.createPolicyEngine(policyEngine);
    }

    private Optional<OdmPolicyResource> findPolicy(OdmPolicyEngineResource policyEngine) {
        OdmPolicySearchOptions filter = new OdmPolicySearchOptions();
        filter.setPolicyEngineName(policyEngine.getName());
        filter.setName(policyName);

        return policyClient.getPolicies(Pageable.ofSize(1), filter).get().findFirst();
    }

}
