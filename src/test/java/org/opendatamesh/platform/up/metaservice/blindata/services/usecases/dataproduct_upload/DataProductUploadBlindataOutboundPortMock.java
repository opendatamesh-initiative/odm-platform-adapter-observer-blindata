package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.DomainTeamInheritanceMode;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDTeamRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductDomainRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductRes;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class DataProductUploadBlindataOutboundPortMock implements DataProductUploadBlindataOutboundPort {

    private final DataProductUploadInitialState initialState;

    DataProductUploadBlindataOutboundPortMock(DataProductUploadInitialState initialState) {
        this.initialState = initialState;
    }

    @Override
    public String getDefaultRoleUuid() {
        return initialState.getDefaultRoleUuid();
    }

    @Override
    public Optional<BDDataProductRes> findDataProduct(String fullyQualifiedName) {
        return Optional.ofNullable(initialState.getExistentDataProduct());
    }

    @Override
    public BDDataProductRes createDataProduct(BDDataProductRes dataProduct) {
        return dataProduct;
    }

    @Override
    public BDDataProductRes updateDataProduct(BDDataProductRes dataProduct) {
        return dataProduct;
    }

    @Override
    public BDStewardshipRoleRes findDataProductRole(String roleUuid) {
        if (initialState.getStewardshipRoles() == null || Objects.equals(roleUuid, initialState.getDefaultRoleUuid())) {
            return initialState.getDataProductRole();
        }
        return initialState.getStewardshipRoles().stream()
                .filter(r -> Objects.equals(roleUuid, r.getUuid()))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<BDStewardshipRoleRes> findStewardshipRolesByName(String roleName) {
        if (initialState.getStewardshipRoles() == null) {
            return Collections.emptyList();
        }
        String search = roleName.toLowerCase(Locale.ROOT);
        return initialState.getStewardshipRoles().stream()
                .filter(r -> r.getName() != null && r.getName().toLowerCase(Locale.ROOT).contains(search))
                .toList();
    }

    @Override
    public Optional<BDShortUserRes> findUser(String username) {
        if (initialState.getUsers() == null) {
            return Optional.ofNullable(initialState.getUser());
        }
        return initialState.getUsers().stream()
                .filter(u -> u.getUsername() != null && u.getUsername().equalsIgnoreCase(username))
                .findFirst();
    }

    @Override
    public Optional<BDTeamRes> findTeam(String teamCode) {
        if (initialState.getTeams() == null) {
            return Optional.empty();
        }
        return initialState.getTeams().stream().filter(t -> Objects.equals(teamCode, t.getCode())).findFirst();
    }

    @Override
    public List<BDStewardshipResponsibilityRes> findDataProductResponsibilities(String userUuid, String roleUuid, String dataProductUuid) {
        if (initialState.getResponsibilities() == null) {
            return initialState.getDataProductResponsibility() == null
                    ? Collections.emptyList()
                    : List.of(initialState.getDataProductResponsibility());
        }
        return initialState.getResponsibilities().stream()
                .filter(r -> r.getUser() != null && Objects.equals(userUuid, r.getUser().getUuid()))
                .filter(r -> r.getStewardshipRole() != null && Objects.equals(roleUuid, r.getStewardshipRole().getUuid()))
                .toList();
    }

    @Override
    public void createDataProductResponsibility(BDStewardshipRoleRes role, BDShortUserRes user, BDDataProductRes dataProduct, Date startDate, Date endDate) {
        //DO NOTHING
    }

    @Override
    public void updateDataProductResponsibility(BDStewardshipResponsibilityRes responsibility) {
        //DO NOTHING
    }

    @Override
    public Map<String, String> getRoleMapping() {
        return initialState.getRoleMapping() == null ? Collections.emptyMap() : initialState.getRoleMapping();
    }

    @Override
    public boolean isRoleMatchByName() {
        return initialState.getRoleMatchByName() == null || initialState.getRoleMatchByName();
    }

    @Override
    public ZoneId getTimeZone() {
        // UTC unless the fixture sets one, so that the tests do not depend on the zone of the machine
        return initialState.getTimeZone() == null ? ZoneOffset.UTC : ZoneId.of(initialState.getTimeZone());
    }

    @Override
    public String getDataProductAdditionalPropertiesRegex() {
        return "\\bx-([\\S]+)";
    }

    @Override
    public Optional<BDDataProductDomainRes> findDataProductDomain(String domainName) {
        return Optional.ofNullable(initialState.getDataProductDomain());
    }

    @Override
    public DomainTeamInheritanceMode getDomainTeamInheritanceMode() {
        return DomainTeamInheritanceMode.parse(initialState.getDomainTeamInheritanceMode());
    }

    @Override
    public boolean isMissingDomainBlocksPublication() {
        return initialState.isMissingDomainBlocksPublication();
    }
}
