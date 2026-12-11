package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductDomainRes;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.DomainTeamInheritanceMode;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDTeamRes;

import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class DataProductUploadBlindataOutboundPortDryRunImpl implements DataProductUploadBlindataOutboundPort {
    private final DataProductUploadBlindataOutboundPort outboundPort;


    public DataProductUploadBlindataOutboundPortDryRunImpl(DataProductUploadBlindataOutboundPort outboundPort) {
        this.outboundPort = outboundPort;
    }

    @Override
    public String getDefaultRoleUuid() {
        return this.outboundPort.getDefaultRoleUuid();
    }

    @Override
    public Optional<BDDataProductRes> findDataProduct(String fullyQualifiedName) {
        return outboundPort.findDataProduct(fullyQualifiedName);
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
        return outboundPort.findDataProductRole(roleUuid);
    }

    @Override
    public List<BDStewardshipRoleRes> findStewardshipRolesByName(String roleName) {
        return outboundPort.findStewardshipRolesByName(roleName);
    }

    @Override
    public Optional<BDShortUserRes> findUser(String username) {
        return outboundPort.findUser(username);
    }

    @Override
    public Optional<BDTeamRes> findTeam(String teamCode) {
        return outboundPort.findTeam(teamCode);
    }

    @Override
    public List<BDStewardshipResponsibilityRes> findDataProductResponsibilities(String userUuid, String roleUuid, String dataProductUuid) {
        return outboundPort.findDataProductResponsibilities(userUuid, roleUuid, dataProductUuid);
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
        return outboundPort.getRoleMapping();
    }

    @Override
    public boolean isRoleMatchByName() {
        return outboundPort.isRoleMatchByName();
    }

    @Override
    public ZoneId getTimeZone() {
        return outboundPort.getTimeZone();
    }

    @Override
    public String getDataProductAdditionalPropertiesRegex() {
        return outboundPort.getDataProductAdditionalPropertiesRegex();
    }

    @Override
    public Optional<BDDataProductDomainRes> findDataProductDomain(String domainName) {
        return outboundPort.findDataProductDomain(domainName);
    }

    @Override
    public DomainTeamInheritanceMode getDomainTeamInheritanceMode() {
        return outboundPort.getDomainTeamInheritanceMode();
    }

    @Override
    public boolean isMissingDomainBlocksPublication() {
        return outboundPort.isMissingDomainBlocksPublication();
    }
}
