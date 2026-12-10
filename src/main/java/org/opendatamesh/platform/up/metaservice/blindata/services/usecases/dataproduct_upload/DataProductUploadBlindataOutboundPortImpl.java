package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.BdDataProductClient;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.BdStewardshipClient;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.BdUserClient;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.BdDataProductConfig;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.BdDataProductResponsibilitiesConfig;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDTeamRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductDomainRes;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.DomainTeamInheritanceMode;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductRes;

import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class DataProductUploadBlindataOutboundPortImpl implements DataProductUploadBlindataOutboundPort {
    private final BdUserClient bdUserClient;
    private final BdDataProductClient bdDataProductClient;
    private final BdStewardshipClient bdStewardshipClient;
    private final BdDataProductConfig dataProductConfig;
    private final BdDataProductResponsibilitiesConfig responsibilitiesConfig;
    private final String defaultRoleUuid;

    public DataProductUploadBlindataOutboundPortImpl(BdUserClient bdUserClient, BdDataProductClient bdDataProductClient, BdStewardshipClient bdStewardshipClient, BdDataProductConfig dataProductConfig, BdDataProductResponsibilitiesConfig responsibilitiesConfig, String defaultRoleUuid) {
        this.bdUserClient = bdUserClient;
        this.bdDataProductClient = bdDataProductClient;
        this.bdStewardshipClient = bdStewardshipClient;
        this.dataProductConfig = dataProductConfig;
        this.responsibilitiesConfig = responsibilitiesConfig;
        this.defaultRoleUuid = defaultRoleUuid;
    }

    @Override
    public String getDefaultRoleUuid() {
        return this.defaultRoleUuid;
    }

    @Override
    public Optional<BDDataProductRes> findDataProduct(String fullyQualifiedName) {
        return bdDataProductClient.getDataProduct(fullyQualifiedName);
    }

    @Override
    public BDDataProductRes createDataProduct(BDDataProductRes dataProduct) {
        return bdDataProductClient.createDataProduct(dataProduct);
    }

    @Override
    public BDDataProductRes updateDataProduct(BDDataProductRes dataProduct) {
        return bdDataProductClient.patchDataProduct(dataProduct);
    }

    @Override
    public BDStewardshipRoleRes findDataProductRole(String roleUuid) {
        return bdStewardshipClient.getRole(roleUuid);
    }

    @Override
    public List<BDStewardshipRoleRes> findStewardshipRolesByName(String roleName) {
        return bdStewardshipClient.searchRoles(roleName);
    }

    @Override
    public Optional<BDShortUserRes> findUser(String username) {
        return bdUserClient.getBlindataUser(username);
    }

    @Override
    public Optional<BDTeamRes> findTeam(String teamCode) {
        return bdUserClient.getTeam(teamCode);
    }

    @Override
    public List<BDStewardshipResponsibilityRes> findDataProductResponsibilities(String userUuid, String roleUuid, String dataProductUuid) {
        return bdStewardshipClient.getDataProductResponsibilities(userUuid, roleUuid, dataProductUuid);
    }

    @Override
    public void createDataProductResponsibility(BDStewardshipRoleRes role, BDShortUserRes user, BDDataProductRes dataProduct, Date startDate, Date endDate) {
        BDStewardshipResponsibilityRes responsibilityRes = new BDStewardshipResponsibilityRes();
        responsibilityRes.setStewardshipRole(role);
        responsibilityRes.setUser(user);
        responsibilityRes.setResourceIdentifier(dataProduct.getUuid());
        responsibilityRes.setResourceName(dataProduct.getName());
        responsibilityRes.setStartDate(startDate != null ? startDate : new Date());
        responsibilityRes.setEndDate(endDate);
        bdStewardshipClient.createResponsibility(responsibilityRes);
    }

    @Override
    public void updateDataProductResponsibility(BDStewardshipResponsibilityRes responsibility) {
        bdStewardshipClient.updateResponsibility(responsibility);
    }

    @Override
    public Map<String, String> getRoleMapping() {
        return responsibilitiesConfig.getRoleMapping();
    }

    @Override
    public boolean isRoleMatchByName() {
        return responsibilitiesConfig.isRoleMatchByName();
    }

    @Override
    public ZoneId getTimeZone() {
        return responsibilitiesConfig.getZoneId();
    }

    @Override
    public String getDataProductAdditionalPropertiesRegex() {
        return dataProductConfig.getAdditionalPropertiesRegex();
    }

    @Override
    public Optional<BDDataProductDomainRes> findDataProductDomain(String domainName) {
        return bdDataProductClient.getDataProductDomain(domainName);
    }

    @Override
    public DomainTeamInheritanceMode getDomainTeamInheritanceMode() {
        return dataProductConfig.getDomainTeamInheritanceMode();
    }

    @Override
    public boolean isMissingDomainBlocksPublication() {
        return dataProductConfig.isMissingDomainBlocksPublication();
    }
}
