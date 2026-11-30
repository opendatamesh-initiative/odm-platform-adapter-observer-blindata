package org.opendatamesh.platform.up.metaservice.blindata.validator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opendatamesh.platform.up.metaservice.blindata.client.odm.OdmPolicyClient;
import org.opendatamesh.platform.up.metaservice.blindata.client.odm.OdmPolicyEngineClient;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyEngineResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyEvaluationEventResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.policy.OdmPolicyResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ValidatorPolicySubscriberTest {

    private static final String ENGINE_NAME = "observer_validator";
    private static final String POLICY_NAME = "observer_validator_policy";

    @Mock
    private OdmPolicyEngineClient policyEngineClient;
    @Mock
    private OdmPolicyClient policyClient;
    @InjectMocks
    private ValidatorPolicySubscriber subscriber;

    private OdmPolicyEngineResource engine;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(subscriber, "validatorIsActive", true);
        ReflectionTestUtils.setField(subscriber, "policyEngineName", ENGINE_NAME);
        ReflectionTestUtils.setField(subscriber, "policyName", POLICY_NAME);
        ReflectionTestUtils.setField(subscriber, "baseUrl", "http://observer");

        engine = new OdmPolicyEngineResource();
        engine.setId(1L);
        engine.setName(ENGINE_NAME);
        engine.setAdapterUrl("http://observer");
        when(policyEngineClient.getPolicyEngines(any(), any())).thenReturn(new PageImpl<>(List.of(engine)));
    }

    @Test
    void createsPolicyWhenMissing() {
        setBlocking(false);
        when(policyClient.getPolicies(any(), any())).thenReturn(Page.empty());

        subscriber.init();

        ArgumentCaptor<OdmPolicyResource> captor = ArgumentCaptor.forClass(OdmPolicyResource.class);
        verify(policyClient).createPolicy(captor.capture());
        assertThat(captor.getValue().getBlockingFlag()).isFalse();
        assertThat(eventNames(captor.getValue())).containsExactlyInAnyOrder("DATA_PRODUCT_CREATION", "DATA_PRODUCT_VERSION_CREATION");
        verify(policyClient, never()).modifyPolicy(any(), any());
    }

    @Test
    void updatesExistingPolicyWhenBlockingFlagDiffers() {
        setBlocking(false);
        OdmPolicyResource existing = existingPolicy(true, "DATA_PRODUCT_CREATION", "DATA_PRODUCT_VERSION_CREATION");
        existing.setRawContent("keep-me");
        when(policyClient.getPolicies(any(), any())).thenReturn(new PageImpl<>(List.of(existing)));

        subscriber.init();

        ArgumentCaptor<OdmPolicyResource> captor = ArgumentCaptor.forClass(OdmPolicyResource.class);
        verify(policyClient).modifyPolicy(eq(10L), captor.capture());
        OdmPolicyResource sent = captor.getValue();
        assertThat(sent.getBlockingFlag()).isFalse();
        assertThat(sent.getId()).isNull();
        assertThat(sent.getRootId()).isEqualTo(10L);
        assertThat(sent.getName()).isEqualTo(POLICY_NAME);
        assertThat(sent.getRawContent()).isEqualTo("keep-me");
        verify(policyClient, never()).createPolicy(any());
    }

    @Test
    void updatesExistingPolicyWhenEvaluationEventsDiffer() {
        setBlocking(true);
        OdmPolicyResource existing = existingPolicy(true, "DATA_PRODUCT_CREATION");
        when(policyClient.getPolicies(any(), any())).thenReturn(new PageImpl<>(List.of(existing)));

        subscriber.init();

        ArgumentCaptor<OdmPolicyResource> captor = ArgumentCaptor.forClass(OdmPolicyResource.class);
        verify(policyClient).modifyPolicy(eq(10L), captor.capture());
        assertThat(eventNames(captor.getValue())).containsExactlyInAnyOrder("DATA_PRODUCT_CREATION", "DATA_PRODUCT_VERSION_CREATION");
    }

    @Test
    void leavesExistingPolicyAloneWhenAligned() {
        setBlocking(true);
        OdmPolicyResource existing = existingPolicy(true, "DATA_PRODUCT_VERSION_CREATION", "DATA_PRODUCT_CREATION");
        when(policyClient.getPolicies(any(), any())).thenReturn(new PageImpl<>(List.of(existing)));

        subscriber.init();

        verify(policyClient, never()).modifyPolicy(any(), any());
        verify(policyClient, never()).createPolicy(any());
    }

    @Test
    void updatesExistingPolicyEngineWhenAdapterUrlDiffers() {
        setBlocking(true);
        engine.setAdapterUrl("http://old-observer");
        when(policyEngineClient.modifyPolicyEngine(eq(1L), any())).thenAnswer(invocation -> invocation.getArgument(1));
        OdmPolicyResource existing = existingPolicy(true, "DATA_PRODUCT_CREATION", "DATA_PRODUCT_VERSION_CREATION");
        when(policyClient.getPolicies(any(), any())).thenReturn(new PageImpl<>(List.of(existing)));

        subscriber.init();

        ArgumentCaptor<OdmPolicyEngineResource> captor = ArgumentCaptor.forClass(OdmPolicyEngineResource.class);
        verify(policyEngineClient).modifyPolicyEngine(eq(1L), captor.capture());
        assertThat(captor.getValue().getAdapterUrl()).isEqualTo("http://observer");
        assertThat(captor.getValue().getName()).isEqualTo(ENGINE_NAME);
        verify(policyEngineClient, never()).createPolicyEngine(any());
    }

    @Test
    void leavesExistingPolicyEngineAloneWhenAdapterUrlMatches() {
        setBlocking(true);
        OdmPolicyResource existing = existingPolicy(true, "DATA_PRODUCT_CREATION", "DATA_PRODUCT_VERSION_CREATION");
        when(policyClient.getPolicies(any(), any())).thenReturn(new PageImpl<>(List.of(existing)));

        subscriber.init();

        verify(policyEngineClient, never()).modifyPolicyEngine(any(), any());
    }

    private void setBlocking(boolean blocking) {
        ReflectionTestUtils.setField(subscriber, "isPolicyBlocking", blocking);
    }

    private OdmPolicyResource existingPolicy(boolean blocking, String... events) {
        OdmPolicyResource policy = new OdmPolicyResource();
        policy.setId(12L);
        policy.setRootId(10L);
        policy.setName(POLICY_NAME);
        policy.setBlockingFlag(blocking);
        policy.setPolicyEngine(engine);
        policy.setEvaluationEvents(List.of(events).stream().map(name -> {
            OdmPolicyEvaluationEventResource event = new OdmPolicyEvaluationEventResource();
            event.setEvent(name);
            return event;
        }).collect(Collectors.toList()));
        return policy;
    }

    private static List<String> eventNames(OdmPolicyResource policy) {
        return policy.getEvaluationEvents().stream().map(OdmPolicyEvaluationEventResource::getEvent).collect(Collectors.toList());
    }
}
