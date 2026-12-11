package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.io.Resources;
import org.assertj.core.util.Lists;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.opendatamesh.dpds.model.info.TeamMember;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.BDAdditionalPropertiesRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductRes;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.exceptions.UseCaseExecutionException;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.exceptions.UseCaseLogger;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.exceptions.UseCaseLoggerContext;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

public class DataProductUploadTest {
    private ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private UseCaseLogger originalLogger;
    private UseCaseLogger mockLogger;

    @BeforeEach
    void setUpLogger() {
        originalLogger = UseCaseLoggerContext.getUseCaseLogger();
        mockLogger = mock(UseCaseLogger.class);
        UseCaseLoggerContext.setUseCaseLogger(mockLogger);
    }

    @AfterEach
    void restoreLogger() {
        UseCaseLoggerContext.setUseCaseLogger(originalLogger);
    }

    private DataProductUploadInitialState load(String fixture) throws IOException {
        return objectMapper.readValue(
                Resources.toByteArray(getClass().getResource(fixture)),
                DataProductUploadInitialState.class
        );
    }

    private DataProductUploadBlindataOutboundPort newPort(DataProductUploadInitialState initialState) {
        return spy(new DataProductUploadBlindataOutboundPortMock(initialState));
    }

    private void run(DataProductUploadInitialState initialState, DataProductUploadBlindataOutboundPort port) throws UseCaseExecutionException {
        new DataProductUpload(new DataProductUploadOdmOutboundPortMock(initialState), port).execute();
    }

    private BDDataProductRes captureCreated(DataProductUploadBlindataOutboundPort port) {
        ArgumentCaptor<BDDataProductRes> captor = ArgumentCaptor.forClass(BDDataProductRes.class);
        verify(port, times(1)).createDataProduct(captor.capture());
        verify(port, never()).updateDataProduct(any());
        return captor.getValue();
    }

    private BDDataProductRes captureUpdated(DataProductUploadBlindataOutboundPort port) {
        ArgumentCaptor<BDDataProductRes> captor = ArgumentCaptor.forClass(BDDataProductRes.class);
        verify(port, times(1)).updateDataProduct(captor.capture());
        verify(port, never()).createDataProduct(any());
        return captor.getValue();
    }

    @Test
    public void testDataProductCreation() throws UseCaseExecutionException, IOException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_1.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, blindataOutboundPort).execute();

        verify(blindataOutboundPort, times(1)).createDataProduct(any());
        verify(blindataOutboundPort, times(0)).updateDataProduct(any());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductAndResponsibilityCreation() throws UseCaseExecutionException, IOException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_2.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, blindataOutboundPort).execute();

        verify(blindataOutboundPort, times(1)).createDataProduct(any());
        verify(blindataOutboundPort, times(0)).updateDataProduct(any());
        verify(blindataOutboundPort, times(1)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductUpdateAndResponsibilityCreation() throws UseCaseExecutionException, IOException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_3.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, blindataOutboundPort).execute();

        verify(blindataOutboundPort, times(0)).createDataProduct(any());
        verify(blindataOutboundPort, times(1)).updateDataProduct(any());
        verify(blindataOutboundPort, times(1)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductCreationDryRun() throws IOException, UseCaseExecutionException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_1.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, new DataProductUploadBlindataOutboundPortDryRunImpl(blindataOutboundPort)).execute();

        verify(blindataOutboundPort, times(0)).createDataProduct(any());
        verify(blindataOutboundPort, times(0)).updateDataProduct(any());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductAndResponsibilityCreationDryRun() throws IOException, UseCaseExecutionException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_2.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, new DataProductUploadBlindataOutboundPortDryRunImpl(blindataOutboundPort)).execute();

        verify(blindataOutboundPort, times(0)).createDataProduct(any());
        verify(blindataOutboundPort, times(0)).updateDataProduct(any());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductUpdateAndResponsibilityCreationDryRun() throws IOException, UseCaseExecutionException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_3.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, new DataProductUploadBlindataOutboundPortDryRunImpl(blindataOutboundPort)).execute();

        verify(blindataOutboundPort, times(0)).createDataProduct(any());
        verify(blindataOutboundPort, times(0)).updateDataProduct(any());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductUploadWithEmptyOwner() throws IOException, UseCaseExecutionException {
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_4.json")),
                DataProductUploadInitialState.class
        );

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, new DataProductUploadBlindataOutboundPortDryRunImpl(blindataOutboundPort)).execute();

        verify(blindataOutboundPort, times(0)).createDataProduct(any());
        verify(blindataOutboundPort, times(0)).updateDataProduct(any());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDataProductCreationWithAdditionalProperties() throws UseCaseExecutionException, IOException {
        // load initial state
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_5.json")),
                DataProductUploadInitialState.class
        );

        // prepare ports
        DataProductUploadOdmOutboundPort odmOutboundPort =
                new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort =
                spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        // execute use case
        new DataProductUpload(odmOutboundPort, blindataOutboundPort).execute();

        // capture arguments passed to createDataProduct and updateDataProduct
        ArgumentCaptor<BDDataProductRes> createCaptor = ArgumentCaptor.forClass(BDDataProductRes.class);
        ArgumentCaptor<BDDataProductRes> updateCaptor = ArgumentCaptor.forClass(BDDataProductRes.class);

        // verify create called once, update never called
        verify(blindataOutboundPort, times(1)).createDataProduct(createCaptor.capture());
        verify(blindataOutboundPort, never()).updateDataProduct(updateCaptor.capture());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());

        // inspect the captured DataProduct for creation
        BDDataProductRes createdDp = createCaptor.getValue();
        assertThat(createdDp).isNotNull();

        List<BDAdditionalPropertiesRes> expectedProps =
                Lists.newArrayList(new BDAdditionalPropertiesRes("property", "propertyToBeImported"));

        assertThat(createdDp.getAdditionalProperties())
                .as("Check that additional properties include the custom prop")
                .usingRecursiveComparison()
                .ignoringCollectionOrder()
                .isEqualTo(expectedProps);

        assertThat(createdDp.getProductType()).isEqualTo("source-aligned");

        // confirm that no update was captured
        assertThat(updateCaptor.getAllValues()).isEmpty();
    }

    @Test
    public void testDataProductCreationWithArrayAdditionalProperties() throws UseCaseExecutionException, IOException {
        // load initial state with array custom properties
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_6.json")),
                DataProductUploadInitialState.class
        );

        // prepare ports
        DataProductUploadOdmOutboundPort odmOutboundPort =
                new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort =
                spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        // execute use case
        new DataProductUpload(odmOutboundPort, blindataOutboundPort).execute();

        // capture arguments passed to createDataProduct
        ArgumentCaptor<BDDataProductRes> createCaptor = ArgumentCaptor.forClass(BDDataProductRes.class);

        // verify create called once, update never called
        verify(blindataOutboundPort, times(1)).createDataProduct(createCaptor.capture());
        verify(blindataOutboundPort, never()).updateDataProduct(any());
        verify(blindataOutboundPort, times(0)).createDataProductResponsibility(any(), any(), any(), any(), any());

        // inspect the captured DataProduct for creation
        BDDataProductRes createdDp = createCaptor.getValue();
        assertThat(createdDp).isNotNull();

        // Check that array properties create multiple separate additional properties
        List<BDAdditionalPropertiesRes> additionalProps = createdDp.getAdditionalProperties();
        assertThat(additionalProps).hasSize(6); // 2 categories + 3 tags + 1 single property

        // Verify that array values create separate properties for each element
        List<BDAdditionalPropertiesRes> tagsProps = additionalProps.stream()
                .filter(prop -> "tags".equals(prop.getName()))
                .collect(Collectors.toList());
        assertThat(tagsProps).hasSize(3);
        assertThat(tagsProps).extracting("value")
                .containsExactlyInAnyOrder("tag1", "tag2", "tag3");

        List<BDAdditionalPropertiesRes> categoriesProps = additionalProps.stream()
                .filter(prop -> "categories".equals(prop.getName()))
                .collect(Collectors.toList());
        assertThat(categoriesProps).hasSize(2);
        assertThat(categoriesProps).extracting("value")
                .containsExactlyInAnyOrder("cat1", "cat2");

        BDAdditionalPropertiesRes singleProp = additionalProps.stream()
                .filter(prop -> "singleProperty".equals(prop.getName()))
                .findFirst()
                .orElse(null);
        assertThat(singleProp).isNotNull();
        assertThat(singleProp.getValue()).isEqualTo("singleValue");
    }

    @Test
    public void testDataProductUpdatePreservesVersion() throws UseCaseExecutionException, IOException {
        // load initial state for update scenario
        DataProductUploadInitialState initialState = objectMapper.readValue(
                Resources.toByteArray(getClass().getResource("initial_state_3.json")),
                DataProductUploadInitialState.class
        );

        // Set an existing version in Blindata that differs from ODM version
        String existingVersionInBlindata = "0.5.0";
        String odmVersion = initialState.getDataProductInfo().getVersion(); // "1.0.0"
        initialState.getExistentDataProduct().setVersion(existingVersionInBlindata);

        DataProductUploadOdmOutboundPort odmOutboundPort = new DataProductUploadOdmOutboundPortMock(initialState);
        DataProductUploadBlindataOutboundPort blindataOutboundPort = spy(new DataProductUploadBlindataOutboundPortMock(initialState));

        new DataProductUpload(odmOutboundPort, blindataOutboundPort).execute();

        // capture arguments passed to updateDataProduct
        ArgumentCaptor<BDDataProductRes> updateCaptor = ArgumentCaptor.forClass(BDDataProductRes.class);

        // verify update called once, create never called
        verify(blindataOutboundPort, times(0)).createDataProduct(any());
        verify(blindataOutboundPort, times(1)).updateDataProduct(updateCaptor.capture());

        // inspect the captured DataProduct for update
        BDDataProductRes updatedDp = updateCaptor.getValue();
        assertThat(updatedDp).isNotNull();

        // Verify that the version is preserved from the old product, not updated from ODM
        assertThat(updatedDp.getVersion())
                .as("Version should be preserved from existing Blindata product, not updated from ODM")
                .isEqualTo(existingVersionInBlindata)
                .isNotEqualTo(odmVersion);
    }


    @Test
    public void testUpdatePreservesStoredTeamWhenModeOff() throws Exception {
        DataProductUploadInitialState state = load("initial_state_7.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        verify(port, never()).findDataProductDomain(any());
    }

    @Test
    public void testCreateWithoutTeamWhenModeOff() throws Exception {
        DataProductUploadInitialState state = load("initial_state_8.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureCreated(port).getTeamCode()).isNull();
        verify(port, never()).findDataProductDomain(any());
    }

    @Test
    public void testCreateAppliesDomainTeamWhenIfMissing() throws Exception {
        DataProductUploadInitialState state = load("initial_state_9.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureCreated(port).getTeamCode()).isEqualTo("dom-team");
    }

    @Test
    public void testUpdateAppliesDomainTeamWhenIfMissingAndStoredTeamEmpty() throws Exception {
        DataProductUploadInitialState state = load("initial_state_10.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("dom-team");
    }

    @Test
    public void testUpdateKeepsStoredTeamWhenIfMissing() throws Exception {
        DataProductUploadInitialState state = load("initial_state_11.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        verify(port, never()).findDataProductDomain(any());
    }

    @Test
    public void testUpdateReplacesStoredTeamWhenAlways() throws Exception {
        DataProductUploadInitialState state = load("initial_state_12.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("dom-team");
    }

    @Test
    public void testDomainNotFoundWarnsWhenBlocking() throws Exception {
        DataProductUploadInitialState state = load("initial_state_13.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        ArgumentCaptor<String> warn = ArgumentCaptor.forClass(String.class);
        verify(mockLogger, times(1)).warn(warn.capture());
        assertThat(warn.getValue()).contains("[#206]");
    }

    @Test
    public void testDomainNotFoundLogsInfoWhenNotBlocking() throws Exception {
        DataProductUploadInitialState state = load("initial_state_14.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        verify(mockLogger, never()).warn(anyString());
        ArgumentCaptor<String> info = ArgumentCaptor.forClass(String.class);
        verify(mockLogger, atLeastOnce()).info(info.capture());
        assertThat(info.getAllValues()).filteredOn(m -> m.contains("not found on Blindata")).hasSize(1)
                .allSatisfy(m -> assertThat(m).doesNotContain("[#206]"));
    }

    @Test
    public void testDomainWithoutTeamKeepsTeamWithoutWarning() throws Exception {
        DataProductUploadInitialState state = load("initial_state_15.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        verify(mockLogger, never()).warn(anyString());

        DataProductUploadInitialState createState = load("initial_state_16.json");
        DataProductUploadBlindataOutboundPort createPort = newPort(createState);
        run(createState, createPort);
        assertThat(captureCreated(createPort).getTeamCode()).isNull();
        verify(mockLogger, never()).warn(anyString());
    }

    @Test
    public void testDryRunLooksUpDomainWithoutWriting() throws Exception {
        DataProductUploadInitialState state = load("initial_state_9.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, new DataProductUploadBlindataOutboundPortDryRunImpl(port));
        verify(port, times(1)).findDataProductDomain("Test Domain");
        verify(port, never()).createDataProduct(any());
        verify(port, never()).updateDataProduct(any());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // DPDS 1.1 info.team (BDMD-5866)
    // ---------------------------------------------------------------------------------------------------------------

    private static Date day(String isoDate) {
        return Date.from(LocalDate.parse(isoDate).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    private static TeamMember member(String username, String role) {
        TeamMember member = new TeamMember();
        member.setUsername(username);
        member.setRole(role);
        return member;
    }

    private static BDStewardshipResponsibilityRes responsibility(long sequenceId, String userUuid, String roleUuid, String startDate, String endDate) {
        BDStewardshipResponsibilityRes responsibility = new BDStewardshipResponsibilityRes();
        responsibility.setSequenceId(sequenceId);
        BDShortUserRes user = new BDShortUserRes();
        user.setUuid(userUuid);
        responsibility.setUser(user);
        BDStewardshipRoleRes role = new BDStewardshipRoleRes();
        role.setUuid(roleUuid);
        responsibility.setStewardshipRole(role);
        responsibility.setResourceIdentifier("dataProductUuid");
        responsibility.setStartDate(startDate == null ? null : day(startDate));
        responsibility.setEndDate(endDate == null ? null : day(endDate));
        return responsibility;
    }

    private static class CreatedResponsibility {
        final String userUuid;
        final String roleUuid;
        final Date startDate;
        final Date endDate;

        CreatedResponsibility(String userUuid, String roleUuid, Date startDate, Date endDate) {
            this.userUuid = userUuid;
            this.roleUuid = roleUuid;
            this.startDate = startDate;
            this.endDate = endDate;
        }

        String key() {
            return userUuid + "/" + roleUuid;
        }
    }

    private List<CreatedResponsibility> createdResponsibilities(DataProductUploadBlindataOutboundPort port) {
        ArgumentCaptor<BDStewardshipRoleRes> role = ArgumentCaptor.forClass(BDStewardshipRoleRes.class);
        ArgumentCaptor<BDShortUserRes> user = ArgumentCaptor.forClass(BDShortUserRes.class);
        ArgumentCaptor<Date> start = ArgumentCaptor.forClass(Date.class);
        ArgumentCaptor<Date> end = ArgumentCaptor.forClass(Date.class);
        verify(port, atLeast(0)).createDataProductResponsibility(role.capture(), user.capture(), any(), start.capture(), end.capture());
        List<CreatedResponsibility> created = new ArrayList<>();
        for (int i = 0; i < role.getAllValues().size(); i++) {
            created.add(new CreatedResponsibility(
                    user.getAllValues().get(i).getUuid(),
                    role.getAllValues().get(i).getUuid(),
                    start.getAllValues().get(i),
                    end.getAllValues().get(i)));
        }
        return created;
    }

    private List<String> createdKeys(DataProductUploadBlindataOutboundPort port) {
        return createdResponsibilities(port).stream().map(CreatedResponsibility::key).collect(Collectors.toList());
    }

    private List<String> warnings() {
        ArgumentCaptor<String> warn = ArgumentCaptor.forClass(String.class);
        verify(mockLogger, atLeast(0)).warn(warn.capture());
        return warn.getAllValues();
    }

    @Test
    public void testTeamFoundSetsTeamCodeOnUpdate() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("sales-analytics");
        verify(port, times(1)).findTeam("sales-analytics");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testTeamFoundSetsTeamCodeOnCreate() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setExistentDataProduct(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureCreated(port).getTeamCode()).isEqualTo("sales-analytics");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testTeamNotFoundKeepsStoredTeamAndWarns() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setTeams(List.of());
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#207]").contains("sales-analytics"));
    }

    @Test
    public void testTeamNotFoundOnCreateLeavesTeamEmpty() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setTeams(List.of());
        state.setExistentDataProduct(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureCreated(port).getTeamCode()).isNull();
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#207]"));
    }

    @Test
    public void testTeamKeptByDomainInheritanceIfMissing() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setDomainTeamInheritanceMode("IF_MISSING");
        state.getExistentDataProduct().setTeamCode(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("sales-analytics");
        verify(port, never()).findDataProductDomain(any());
    }

    @Test
    public void testTeamReplacedByDomainTeamWhenAlways() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setDomainTeamInheritanceMode("ALWAYS");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("dom-team");
        verify(port, times(1)).findTeam("sales-analytics");
    }

    @Test
    public void testNoTeamBehavesAsBefore() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().setTeam(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(captureUpdated(port).getTeamCode()).isEqualTo("team-a");
        verify(port, never()).findTeam(any());
        verify(port, never()).findStewardshipRolesByName(any());
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(createdKeys(port)).containsExactly("john-uuid/owner-role-uuid");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testMembersGetResponsibilitiesWithMappedAndMatchedRoles() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);

        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid",       // implicit owner, defaultRoleUuid
                "jane-uuid/steward-role-uuid",     // roleMapping, key compared ignoring case and spaces
                "alex-uuid/tech-role-uuid"        // matched by name, the role applicable to data products
        );
        CreatedResponsibility jane = created.stream().filter(c -> c.userUuid.equals("jane-uuid")).findFirst().orElseThrow();
        assertThat(jane.startDate).isEqualTo(day("2026-01-10"));
        assertThat(jane.endDate).isNull();
        assertThat(created).allSatisfy(c -> assertThat(c.endDate).isNull());
        // mapped role: no name search
        verify(port, never()).findStewardshipRolesByName("Data Steward");
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testUnknownRoleWarnsAndSkipsMember() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setRole("chief data officer");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#209]").contains("alex.brown@company.com").contains("chief data officer"));
    }

    @Test
    public void testRoleNotApplicableToDataProductsIsUnresolved() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getStewardshipRoles().removeIf(r -> r.getUuid().equals("tech-role-uuid"));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-system-role-uuid").hasSize(2);
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#209]").contains("cannot be assigned to data products"));
    }

    @Test
    public void testRoleMatchByNameDisabled() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setRoleMatchByName(false);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        verify(port, never()).findStewardshipRolesByName(any());
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#209]").contains("roleMatchByName"));
    }

    @Test
    public void testMappedRoleNotFoundOnBlindata() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getRoleMapping().put("Data Steward", "missing-role-uuid");
        state.getRoleMapping().remove("datasteward");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#209]").contains("missing-role-uuid"));
    }

    @Test
    public void testMemberWithoutRoleWarnsAndSkips() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setRole(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#208]").contains("alex.brown@company.com"));
    }

    @Test
    public void testMemberWithInvalidDateWarnsAndSkips() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("30/06/2026");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#210]").contains("30/06/2026"));
    }

    @Test
    public void testUnknownMemberUserWarnsAndSkips() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getUsers().removeIf(u -> u.getUuid().equals("alex-uuid"));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#76]").contains("alex.brown@company.com"));
    }

    @Test
    public void testImplicitOwnerRoleMissingKeepsWarning77() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setDataProductRole(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#77]"));
    }

    @Test
    public void testOwnerListedAsMemberIsNotDuplicated() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().add(member("John.Doe@Company.com", "owner"));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        // the member entry (role "owner" matched by name to the defaultRoleUuid role) replaces the implicit owner:
        // one responsibility for John
        assertThat(createdKeys(port)).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        verify(port, never()).findDataProductRole("owner-role-uuid");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testExistingResponsibilityForSameUserAndRoleIsNotDuplicated() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(1L, "jane-uuid", "steward-role-uuid", "2026-01-10", null),
                // another role of the owner does not count as its owner responsibility
                responsibility(2L, "john-uuid", "tech-role-uuid", "2025-01-01", null),
                // ended responsibility of Alex with the same role: a new one is created
                responsibility(3L, "alex-uuid", "tech-role-uuid", "2020-01-01", "2021-01-01")
        )));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "alex-uuid/tech-role-uuid");
        verify(port, never()).updateDataProductResponsibility(any());
    }

    @Test
    public void testDateOutClosesActiveResponsibility() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2026-06-30");
        BDStewardshipResponsibilityRes active = responsibility(7L, "alex-uuid", "tech-role-uuid", "2025-01-01", null);
        state.setResponsibilities(new ArrayList<>(List.of(active)));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);

        ArgumentCaptor<BDStewardshipResponsibilityRes> updated = ArgumentCaptor.forClass(BDStewardshipResponsibilityRes.class);
        verify(port, times(1)).updateDataProductResponsibility(updated.capture());
        assertThat(updated.getValue().getSequenceId()).isEqualTo(7L);
        assertThat(updated.getValue().getEndDate()).isEqualTo(day("2026-06-30"));
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
    }

    @Test
    public void testDateOutAlreadySetIsNotUpdatedAgain() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2999-06-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2025-01-01", "2999-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
    }

    @Test
    public void testDateOutInThePastWithoutActiveResponsibilityDoesNothing() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2020-06-30");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testDateOutInTheFutureCreatesResponsibilityWithEndDate() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2026-01-01");
        alex.setDateOut("2999-12-31");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        CreatedResponsibility created = createdResponsibilities(port).stream()
                .filter(c -> c.userUuid.equals("alex-uuid")).findFirst().orElseThrow();
        assertThat(created.startDate).isEqualTo(day("2026-01-01"));
        assertThat(created.endDate).isEqualTo(day("2999-12-31"));
    }

    @Test
    public void testDateOutDoesNotCloseAResponsibilityStartedLater() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        // Alex left and came back: the old entry has a dateOut, the new one a later dateIn
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2025-06-30");
        TeamMember back = member("alex.brown@company.com", "technical owner");
        back.setDateIn("2026-01-01");
        state.getDataProductInfo().getTeam().getMembers().add(back);
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(1L, "alex-uuid", "tech-role-uuid", "2020-01-01", "2025-06-30"),
                responsibility(2L, "alex-uuid", "tech-role-uuid", "2026-01-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
    }

    @Test
    public void testNeverClosesResponsibilitiesOfUsersNotInTheDescriptor() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        BDShortUserRes former = new BDShortUserRes();
        former.setUuid("gone-uuid");
        former.setUsername("former.member@company.com");
        state.getUsers().add(former);
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(9L, "gone-uuid", "steward-role-uuid", "2020-01-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        verify(port, never()).updateDataProductResponsibility(any());
        verify(port, never()).findDataProductResponsibilities(eq("gone-uuid"), any(), any());
    }

    @Test
    public void testTeamDryRunReadsButDoesNotWrite() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2026-06-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2025-01-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, new DataProductUploadBlindataOutboundPortDryRunImpl(port));
        verify(port, times(1)).findTeam("sales-analytics");
        verify(port, times(1)).findStewardshipRolesByName("technical owner");
        verify(port, never()).updateDataProduct(any());
        verify(port, never()).createDataProductResponsibility(any(), any(), any(), any(), any());
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(warnings()).isEmpty();
    }

    private List<String> infos() {
        ArgumentCaptor<String> info = ArgumentCaptor.forClass(String.class);
        verify(mockLogger, atLeast(0)).info(info.capture());
        return info.getAllValues();
    }

    private static CreatedResponsibility createdFor(List<CreatedResponsibility> created, String key) {
        return created.stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow();
    }

    /**
     * The owner as written by the CLI template and the blueprints: a member with role "owner", default empty
     * roleMapping, and no stewardship role named "owner" on Blindata.
     */
    private DataProductUploadInitialState ownerListedWithRole(String role) throws IOException {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getStewardshipRoles().removeIf(r -> r.getUuid().equals("owner-role-uuid"));
        TeamMember owner = member("john.doe@company.com", role);
        owner.setDateIn("2026-02-01");
        state.getDataProductInfo().getTeam().getMembers().add(0, owner);
        return state;
    }

    @Test
    public void testOwnerMemberWithUnresolvedRoleFallsBackToDefaultRole() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);

        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        // the member entry's dates, not the implicit owner (no dates)
        assertThat(createdFor(created, "john-uuid/owner-role-uuid").startDate).isEqualTo(day("2026-02-01"));
        assertThat(warnings()).isEmpty();
        assertThat(infos()).anySatisfy(i -> assertThat(i).contains("john.doe@company.com").contains("default owner role is assigned instead"));
    }

    @Test
    public void testOwnerMemberWithUnresolvedRoleDoesNotWarnInDryRun() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, new DataProductUploadBlindataOutboundPortDryRunImpl(port));
        verify(port, never()).createDataProductResponsibility(any(), any(), any(), any(), any());
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerMemberWithoutRoleFallsBackToDefaultRole() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(createdFor(created, "john-uuid/owner-role-uuid").startDate).isEqualTo(day("2026-02-01"));
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerMemberWithMappedRoleNotFoundFallsBackToDefaultRole() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.getRoleMapping().put("owner", "missing-role-uuid");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerMemberWithRoleNotApplicableToDataProductsFallsBackToDefaultRole() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("technical owner");
        state.getDataProductInfo().getTeam().getMembers().remove(2); // alex, same role
        state.getStewardshipRoles().removeIf(r -> r.getUuid().equals("tech-role-uuid"));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerMemberWithAnotherRoleKeepsImplicitOwner() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("Data Steward");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/steward-role-uuid",     // member entry, with its dateIn
                "john-uuid/owner-role-uuid",       // implicit owner, no dates
                "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(createdFor(created, "john-uuid/steward-role-uuid").startDate).isEqualTo(day("2026-02-01"));
        assertThat(createdFor(created, "john-uuid/owner-role-uuid").startDate).isNotEqualTo(day("2026-02-01"));
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerMemberWithAnotherRoleAndAFallbackEntryHasNoImplicitOwner() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("Data Steward");
        TeamMember ownerAgain = member("john.doe@company.com", "owner");
        ownerAgain.setDateIn("2026-03-01");
        state.getDataProductInfo().getTeam().getMembers().add(ownerAgain);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/steward-role-uuid", "john-uuid/owner-role-uuid",
                "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(createdFor(created, "john-uuid/owner-role-uuid").startDate).isEqualTo(day("2026-03-01"));
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerFallbackDoesNotApplyToOtherMembersWithTheSameRole() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("product owner");
        // non-owner members with the same unresolved role, after the owner entry has filled the role cache
        state.getDataProductInfo().getTeam().getMembers().get(2).setRole("product owner");
        state.getDataProductInfo().getTeam().getMembers().add(member("jane.smith@company.com", "Product Owner"));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).hasSize(2).allSatisfy(w -> assertThat(w).contains("[#209]"));
        assertThat(warnings()).anySatisfy(w -> assertThat(w).contains("alex.brown@company.com"));
        assertThat(warnings()).anySatisfy(w -> assertThat(w).contains("jane.smith@company.com"));
        // one role lookup for "product owner": the cache holds the unresolved result, not the owner fallback
        verify(port, times(1)).findStewardshipRolesByName("product owner");
    }

    @Test
    public void testOwnerFallbackWithDateOutClosesTheOwnerResponsibility() throws Exception {
        // the dateOut is not reached yet: the entry still stands for the owner
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.getDataProductInfo().getTeam().getMembers().get(0).setDateOut("2026-06-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(5L, "john-uuid", "owner-role-uuid", "2025-01-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, clock);
        ArgumentCaptor<BDStewardshipResponsibilityRes> updated = ArgumentCaptor.forClass(BDStewardshipResponsibilityRes.class);
        verify(port, times(1)).updateDataProductResponsibility(updated.capture());
        assertThat(updated.getValue().getSequenceId()).isEqualTo(5L);
        assertThat(updated.getValue().getEndDate()).isEqualTo(day("2026-06-30"));
        // no implicit owner responsibility to reopen it
        assertThat(createdKeys(port)).doesNotContain("john-uuid/owner-role-uuid");
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testOwnerFallbackWithDefaultRoleMissingWarns77Once() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.setDataProductRole(null);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#77]"));
    }

    @Test
    public void testOwnerMemberUnknownUserWarns76Once() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.getUsers().removeIf(u -> u.getUuid().equals("john-uuid"));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#76]").contains("john.doe@company.com"));
    }

    @Test
    public void testOwnerMemberWithInvalidDateKeepsImplicitOwner() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.getDataProductInfo().getTeam().getMembers().get(0).setDateIn("01/02/2026");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#210]"));
    }

    private static final Clock DECEMBER_2026 = Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC);

    private BDStewardshipResponsibilityRes updatedResponsibility(DataProductUploadBlindataOutboundPort port) {
        ArgumentCaptor<BDStewardshipResponsibilityRes> updated = ArgumentCaptor.forClass(BDStewardshipResponsibilityRes.class);
        verify(port, times(1)).updateDataProductResponsibility(updated.capture());
        return updated.getValue();
    }

    @Test
    public void testEndedOwnerFallbackEntryKeepsImplicitOwner() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.getDataProductInfo().getTeam().getMembers().get(0).setDateOut("2026-06-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(5L, "john-uuid", "owner-role-uuid", "2026-02-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        // the ended entry closes its responsibility
        BDStewardshipResponsibilityRes closed = updatedResponsibility(port);
        assertThat(closed.getSequenceId()).isEqualTo(5L);
        assertThat(closed.getEndDate()).isEqualTo(day("2026-06-30"));
        // the current owner still gets the implicit owner responsibility, from now
        CreatedResponsibility implicitOwner = createdFor(createdResponsibilities(port), "john-uuid/owner-role-uuid");
        assertThat(implicitOwner.startDate.toInstant()).isEqualTo(DECEMBER_2026.instant());
        assertThat(implicitOwner.endDate).isNull();
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testEndedOwnerEntryWithResolvedDefaultRoleKeepsImplicitOwner() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember owner = member("john.doe@company.com", "Owner"); // matched by name to the defaultRoleUuid role
        owner.setDateIn("2026-02-01");
        owner.setDateOut("2026-06-30");
        state.getDataProductInfo().getTeam().getMembers().add(owner);
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        // nothing to assign for the ended entry, the implicit owner responsibility is created
        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        assertThat(createdFor(created, "john-uuid/owner-role-uuid").endDate).isNull();
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(warnings()).isEmpty();
    }

    @Test
    public void testEndedResponsibilityIsReopenedWhenDateOutIsRemoved() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateIn("2026-01-01");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2026-01-01", "2026-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        BDStewardshipResponsibilityRes reopened = updatedResponsibility(port);
        assertThat(reopened.getSequenceId()).isEqualTo(7L);
        assertThat(reopened.getEndDate()).isNull();
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
        assertThat(infos()).anySatisfy(i -> assertThat(i).contains("alex.brown@company.com").contains("reopened"));
    }

    @Test
    public void testEndedResponsibilityIsExtendedWhenDateOutMovesLater() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2026-01-01");
        alex.setDateOut("2027-03-31");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2026-01-01", "2026-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        BDStewardshipResponsibilityRes extended = updatedResponsibility(port);
        assertThat(extended.getSequenceId()).isEqualTo(7L);
        assertThat(extended.getEndDate()).isEqualTo(day("2027-03-31"));
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
        assertThat(infos()).anySatisfy(i -> assertThat(i).contains("alex.brown@company.com").contains("extended to end on: 2027-03-31"));
    }

    @Test
    public void testEndedResponsibilityIsExtendedToALaterPastDateOut() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2026-01-01");
        alex.setDateOut("2026-09-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2026-01-01", "2026-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        assertThat(updatedResponsibility(port).getEndDate()).isEqualTo(day("2026-09-30"));
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
    }

    @Test
    public void testEndedResponsibilityWithTheSameDatesIsLeftAsIs() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2026-01-01");
        alex.setDateOut("2026-06-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2026-01-01", "2026-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
    }

    @Test
    public void testEndedResponsibilityWithAnotherStartIsNotReopened() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateIn("2026-01-01");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2025-01-01", "2025-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        verify(port, never()).updateDataProductResponsibility(any());
        CreatedResponsibility created = createdFor(createdResponsibilities(port), "alex-uuid/tech-role-uuid");
        assertThat(created.startDate).isEqualTo(day("2026-01-01"));
        assertThat(created.endDate).isNull();
    }

    @Test
    public void testReopeningInDryRunDoesNotWrite() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateIn("2026-01-01");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2026-01-01", "2026-06-30"))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, new DataProductUploadBlindataOutboundPortDryRunImpl(port), DECEMBER_2026);
        verify(port, never()).updateDataProductResponsibility(any());
        verify(port, never()).createDataProductResponsibility(any(), any(), any(), any(), any());
    }

    @Test
    public void testDateOutEqualToDateInWarnsAndSkips() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2027-03-01");
        alex.setDateOut("2027-03-01");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        assertThat(createdKeys(port)).containsExactlyInAnyOrder("john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#210]").contains("alex.brown@company.com")
                .contains("dateOut: 2027-03-01 not after dateIn: 2027-03-01"));
        verify(port, never()).findUser("alex.brown@company.com");
    }

    @Test
    public void testDateOutBeforeDateInWarnsAndSkips() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2027-03-01");
        alex.setDateOut("2027-02-01");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2026-01-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        // the member is skipped: its active responsibility is not closed
        verify(port, never()).updateDataProductResponsibility(any());
        assertThat(createdKeys(port)).doesNotContain("alex-uuid/tech-role-uuid");
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#210]").contains("not after dateIn"));
    }

    @Test
    public void testOwnerEntryWithDateOutNotAfterDateInKeepsImplicitOwner() throws Exception {
        DataProductUploadInitialState state = ownerListedWithRole("owner");
        state.getDataProductInfo().getTeam().getMembers().get(0).setDateOut("2026-02-01");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, DECEMBER_2026);
        List<CreatedResponsibility> created = createdResponsibilities(port);
        assertThat(created).extracting(CreatedResponsibility::key).containsExactlyInAnyOrder(
                "john-uuid/owner-role-uuid", "jane-uuid/steward-role-uuid", "alex-uuid/tech-role-uuid");
        // the implicit owner, not the invalid entry
        assertThat(createdFor(created, "john-uuid/owner-role-uuid").startDate.toInstant()).isEqualTo(DECEMBER_2026.instant());
        assertThat(warnings()).hasSize(1).allSatisfy(w -> assertThat(w).contains("[#210]").contains("john.doe@company.com"));
    }

    // dateIn / dateOut time zone

    private void run(DataProductUploadInitialState initialState, DataProductUploadBlindataOutboundPort port, Clock clock) throws UseCaseExecutionException {
        new DataProductUpload(new DataProductUploadOdmOutboundPortMock(initialState), port, clock).execute();
    }

    private static Date dayIn(String isoDate, String zone) {
        return Date.from(LocalDate.parse(isoDate).atStartOfDay(ZoneId.of(zone)).toInstant());
    }

    @Test
    public void testDatesAreStartOfDayInTheConfiguredTimeZone() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setTimeZone("America/New_York");
        TeamMember alex = state.getDataProductInfo().getTeam().getMembers().get(1);
        alex.setDateIn("2026-01-01");
        alex.setDateOut("2999-12-31");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port);
        CreatedResponsibility created = createdFor(createdResponsibilities(port), "alex-uuid/tech-role-uuid");
        assertThat(created.startDate).isEqualTo(dayIn("2026-01-01", "America/New_York")).isNotEqualTo(day("2026-01-01"));
        assertThat(created.endDate).isEqualTo(dayIn("2999-12-31", "America/New_York"));
        assertThat(created.startDate.toInstant()).isEqualTo(Instant.parse("2026-01-01T05:00:00Z"));
    }

    @Test
    public void testDatesUseTheJvmZoneWhenNoTimeZoneIsConfigured() throws Exception {
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateIn("2026-01-01");
        DataProductUploadBlindataOutboundPort port = newPort(state);
        doReturn(null).when(port).getTimeZone();
        run(state, port);
        CreatedResponsibility created = createdFor(createdResponsibilities(port), "alex-uuid/tech-role-uuid");
        assertThat(created.startDate).isEqualTo(Date.from(LocalDate.parse("2026-01-01").atStartOfDay(ZoneId.systemDefault()).toInstant()));
    }

    @Test
    public void testDateOutIsExclusiveInTheConfiguredTimeZone() throws Exception {
        // 2026-06-30 02:00 UTC is still 2026-06-29 in New York: a dateOut of 2026-06-30 has not been reached there
        Clock clock = Clock.fixed(Instant.parse("2026-06-30T02:00:00Z"), ZoneOffset.UTC);

        DataProductUploadInitialState newYork = load("initial_state_17.json");
        newYork.setTimeZone("America/New_York");
        newYork.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2026-06-30");
        DataProductUploadBlindataOutboundPort newYorkPort = newPort(newYork);
        run(newYork, newYorkPort, clock);
        CreatedResponsibility created = createdFor(createdResponsibilities(newYorkPort), "alex-uuid/tech-role-uuid");
        assertThat(created.endDate).isEqualTo(dayIn("2026-06-30", "America/New_York"));

        // in UTC the member left at 2026-06-30 00:00: nothing to assign
        DataProductUploadInitialState utc = load("initial_state_17.json");
        utc.setTimeZone("UTC");
        utc.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2026-06-30");
        DataProductUploadBlindataOutboundPort utcPort = newPort(utc);
        run(utc, utcPort, clock);
        assertThat(createdKeys(utcPort)).doesNotContain("alex-uuid/tech-role-uuid");
    }

    @Test
    public void testDateOutClosesActiveResponsibilityAtStartOfDayInTheConfiguredTimeZone() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-06-29T12:00:00Z"), ZoneOffset.UTC);
        DataProductUploadInitialState state = load("initial_state_17.json");
        state.setTimeZone("Europe/Rome");
        state.getDataProductInfo().getTeam().getMembers().get(1).setDateOut("2026-06-30");
        state.setResponsibilities(new ArrayList<>(List.of(
                responsibility(7L, "alex-uuid", "tech-role-uuid", "2025-01-01", null))));
        DataProductUploadBlindataOutboundPort port = newPort(state);
        run(state, port, clock);
        ArgumentCaptor<BDStewardshipResponsibilityRes> updated = ArgumentCaptor.forClass(BDStewardshipResponsibilityRes.class);
        verify(port, times(1)).updateDataProductResponsibility(updated.capture());
        assertThat(updated.getValue().getEndDate().toInstant()).isEqualTo(Instant.parse("2026-06-29T22:00:00Z"));
    }

    @Test
    public void testNormalizeRoleKey() {
        assertThat(DataProductUpload.normalizeRoleKey("Data Steward")).isEqualTo("datasteward");
        assertThat(DataProductUpload.normalizeRoleKey("[data steward]")).isEqualTo("datasteward");
        assertThat(DataProductUpload.normalizeRoleKey("technical-owner")).isEqualTo("technical-owner");
        assertThat(DataProductUpload.normalizeRoleKey(null)).isEmpty();
    }
}
