package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.opendatamesh.dpds.model.DataProductVersion;
import org.opendatamesh.dpds.parser.ParserFactory;
import org.opendatamesh.platform.up.metaservice.blindata.adapter.events.Event;
import org.opendatamesh.platform.up.metaservice.blindata.adapter.events.EventType;
import org.opendatamesh.platform.up.metaservice.blindata.adapter.events.states.ActivityEventState;
import org.opendatamesh.platform.up.metaservice.blindata.adapter.events.states.DataProductEventState;
import org.opendatamesh.platform.up.metaservice.blindata.adapter.events.states.DataProductVersionEventState;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.BdDataProductClient;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.BdStewardshipClient;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.BdUserClient;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.BdDataProductConfig;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.BdDataProductResponsibilitiesConfig;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.notification.v2.eventcontents.DataProductInitializedEventContentResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.notification.v2.eventcontents.DataProductVersionPublishedEventContentResource;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.notification.v2.internal.EventTypeV2;
import org.opendatamesh.platform.up.metaservice.blindata.resources.odm.notification.v2.internal.EventV2;
import org.opendatamesh.platform.up.metaservice.blindata.utils.usecases.UseCase;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.UseCaseDryRunFactory;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.UseCaseFactory;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.exceptions.UseCaseInitException;
import org.opendatamesh.platform.up.metaservice.blindata.services.v2.devopsevents.DevOpsActivityEventResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Set;

import static org.opendatamesh.platform.up.metaservice.blindata.adapter.events.EventType.*;
import static org.opendatamesh.platform.up.metaservice.blindata.resources.odm.notification.v2.internal.EventTypeV2.DATA_PRODUCT_INITIALIZED;
import static org.opendatamesh.platform.up.metaservice.blindata.resources.odm.notification.v2.internal.EventTypeV2.DATA_PRODUCT_VERSION_PUBLISHED;

@Component
public class DataProductUploadFactory implements UseCaseFactory, UseCaseDryRunFactory {

    @Autowired
    private BdUserClient bdUserClient;
    @Autowired
    private BdDataProductClient bdDataProductClient;
    @Autowired
    private BdStewardshipClient bdStewardshipClient;
    @Autowired
    private BdDataProductConfig dataProductConfig;
    @Autowired
    private BdDataProductResponsibilitiesConfig responsibilitiesConfig;
    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DevOpsActivityEventResolver devOpsActivityEventResolver;

    @Value("${blindata.roleUuid}")
    private String roleUuid;

    private final Set<EventType> supportedEventTypes = Set.of(
            DATA_PRODUCT_CREATED,
            DATA_PRODUCT_VERSION_CREATED,
            DATA_PRODUCT_ACTIVITY_COMPLETED
    );

    private final Set<EventTypeV2> supportedEventTypesV2 = Set.of(
            DATA_PRODUCT_INITIALIZED,
            DATA_PRODUCT_VERSION_PUBLISHED,
            EventTypeV2.ACTIVITY_SUCCEEDED,
            EventTypeV2.ACTIVITY_FAILED
    );


    @Override
    public UseCase getUseCase(Event event) throws UseCaseInitException {
        if (!supportedEventTypes.contains(event.getEventType())) {
            throw new UseCaseInitException("Failed to init DataProductUpload use case, unsupported event type: " + event.getEventType());
        }
        try {
            DataProductUploadBlindataOutboundPort blindataOutboundPort = new DataProductUploadBlindataOutboundPortImpl(
                    bdUserClient,
                    bdDataProductClient,
                    bdStewardshipClient,
                    dataProductConfig,
                    responsibilitiesConfig,
                    roleUuid);
            DataProductUploadOdmOutboundPort odmOutboundPort = initOdmOutboundPort(event);
            return new DataProductUpload(
                    odmOutboundPort,
                    blindataOutboundPort
            );
        } catch (Exception e) {
            throw new UseCaseInitException("Failed to init DataProductUpload use case.", e);
        }
    }

    @Override
    public UseCase getUseCaseV2(EventV2 event) throws UseCaseInitException {
        if (!supportedEventTypesV2.contains(event.getEventType())) {
            throw new UseCaseInitException("Failed to init DataProductUpload use case, unsupported event type: " + event.getEventType());
        }
        try {
            DataProductUploadBlindataOutboundPort blindataOutboundPort = new DataProductUploadBlindataOutboundPortImpl(
                    bdUserClient,
                    bdDataProductClient,
                    bdStewardshipClient,
                    dataProductConfig,
                    responsibilitiesConfig,
                    roleUuid);
            DataProductUploadOdmOutboundPort odmOutboundPort = initOdmOutboundPortV2(event);
            return new DataProductUpload(
                    odmOutboundPort,
                    blindataOutboundPort
            );
        } catch (Exception e) {
            throw new UseCaseInitException("Failed to init DataProductUpload use case.", e);
        }
    }

    private DataProductUploadOdmOutboundPort initOdmOutboundPort(Event event) throws UseCaseInitException {
        Object afterState = event.getAfterState();
        if (afterState == null) {
            throw new UseCaseInitException("AfterState is null for event type: " + event.getEventType());
        }
        switch (event.getEventType()) {
            case DATA_PRODUCT_CREATED: {
                DataProductEventState state = castAfterState(afterState, DataProductEventState.class);
                if (state.getDataProduct() == null) {
                    throw new UseCaseInitException("dataProduct is null in afterState for event type: " + event.getEventType());
                }
                return new DataProductUploadOdmOutboundPortImpl(state.getDataProduct());
            }
            case DATA_PRODUCT_VERSION_CREATED: {
                DataProductVersionEventState state = castAfterState(afterState, DataProductVersionEventState.class);
                return createOutboundPortFromDataProductVersion(state.getDataProductVersion(), event.getEventType());
            }
            case DATA_PRODUCT_ACTIVITY_COMPLETED: {
                ActivityEventState state = castAfterState(afterState, ActivityEventState.class);
                return createOutboundPortFromDataProductVersion(state.getDataProductVersion(), event.getEventType());
            }
            default:
                throw new UseCaseInitException("Unsupported event type: " + event.getEventType());
        }
    }

    private DataProductUploadOdmOutboundPort createOutboundPortFromDataProductVersion(
            DataProductVersion dataProductVersion,
            EventType eventType
    ) throws UseCaseInitException {
        if (dataProductVersion == null) {
            throw new UseCaseInitException("dataProductVersion is null in afterState for event type: " + eventType);
        }
        if (dataProductVersion.getInfo() == null) {
            throw new UseCaseInitException("dataProductVersion.info is null in afterState for event type: " + eventType);
        }
        return new DataProductUploadOdmOutboundPortImpl(dataProductVersion.getInfo());
    }

    private <T> T castAfterState(Object afterState, Class<T> expectedClass) throws UseCaseInitException {
        if (!expectedClass.isInstance(afterState)) {
            throw new UseCaseInitException("Invalid afterState type for " + expectedClass.getSimpleName() + " event: " +
                    afterState.getClass().getTypeName());
        }
        return expectedClass.cast(afterState);
    }

    private DataProductUploadOdmOutboundPort initOdmOutboundPortV2(EventV2 event) throws UseCaseInitException {
        Object eventContent = event.getEventContent();
        if (eventContent == null) {
            throw new UseCaseInitException("Event content is null for event type: " + event.getEventType());
        }
        try {
            switch (event.getEventType()) {
                case DATA_PRODUCT_INITIALIZED: {
                    DataProductInitializedEventContentResource dataProductInitializedEventContentResource = objectMapper.readValue(eventContent.toString(), DataProductInitializedEventContentResource.class);
                    return new DataProductUploadOdmOutboundPortImpl(dataProductInitializedEventContentResource.getDataProduct());
                }
                case DATA_PRODUCT_VERSION_PUBLISHED: {
                    DataProductVersionPublishedEventContentResource dataProductVersionPublishedEventContentResource = objectMapper.readValue(eventContent.toString(), DataProductVersionPublishedEventContentResource.class);
                    DataProductVersion dataProductVersion = ParserFactory.getParser().deserialize(dataProductVersionPublishedEventContentResource.getDataProductVersion().getContent());
                    return new DataProductUploadOdmOutboundPortImpl(dataProductVersion.getInfo());
                }
                case ACTIVITY_SUCCEEDED:
                case ACTIVITY_FAILED: {
                    DataProductVersion dataProductVersion = devOpsActivityEventResolver.dataProductVersionOf(event);
                    if (dataProductVersion.getInfo() == null) {
                        throw new UseCaseInitException("dataProductVersion.info is null in Registry V2 content for event type: " + event.getEventType());
                    }
                    return new DataProductUploadOdmOutboundPortImpl(dataProductVersion.getInfo());
                }
                default:
                    throw new UseCaseInitException("Unsupported event type: " + event.getEventType());
            }
        } catch (IOException e) {
            throw new UseCaseInitException("Failed to parse event content.", e);
        }
    }


    @Override
    public UseCase getUseCaseDryRun(Event event) throws UseCaseInitException {
        if (!supportedEventTypes.contains(event.getEventType())) {
            throw new UseCaseInitException("Failed to init DataProductUpload use case, unsupported event type: " + event.getEventType());
        }
        try {
            DataProductUploadBlindataOutboundPort blindataOutboundPort = new DataProductUploadBlindataOutboundPortImpl(
                    bdUserClient,
                    bdDataProductClient,
                    bdStewardshipClient,
                    dataProductConfig,
                    responsibilitiesConfig,
                    roleUuid);
            DataProductUploadOdmOutboundPort odmOutboundPort = initOdmOutboundPort(event);
            return new DataProductUpload(
                    odmOutboundPort,
                    new DataProductUploadBlindataOutboundPortDryRunImpl(blindataOutboundPort)
            );
        } catch (Exception e) {
            throw new UseCaseInitException("Failed to init DataProductUpload use case.", e);
        }
    }
}
