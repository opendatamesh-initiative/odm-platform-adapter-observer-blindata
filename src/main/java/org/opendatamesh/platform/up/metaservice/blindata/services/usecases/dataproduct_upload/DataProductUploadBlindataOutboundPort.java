package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDTeamRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductDomainRes;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.DomainTeamInheritanceMode;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;

import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

interface DataProductUploadBlindataOutboundPort {

    String getDefaultRoleUuid();

    Optional<BDDataProductRes> findDataProduct(String fullyQualifiedName);

    BDDataProductRes createDataProduct(BDDataProductRes dataProduct);

    BDDataProductRes updateDataProduct(BDDataProductRes dataProduct);

    BDStewardshipRoleRes findDataProductRole(String roleUuid);

    /**
     * Stewardship roles whose name contains {@code roleName}; the caller filters the exact matches.
     */
    List<BDStewardshipRoleRes> findStewardshipRolesByName(String roleName);

    Optional<BDShortUserRes> findUser(String username);

    Optional<BDTeamRes> findTeam(String teamCode);

    /**
     * Responsibilities, active or ended, of the user with the role on the data product.
     */
    List<BDStewardshipResponsibilityRes> findDataProductResponsibilities(String userUuid, String roleUuid, String dataProductUuid);

    void createDataProductResponsibility(BDStewardshipRoleRes role, BDShortUserRes user, BDDataProductRes dataProduct, Date startDate, Date endDate);

    void updateDataProductResponsibility(BDStewardshipResponsibilityRes responsibility);

    Map<String, String> getRoleMapping();

    boolean isRoleMatchByName();

    /**
     * Zone of the team members' {@code dateIn} / {@code dateOut} days ({@code blindata.dataProducts.timeZone}, the JVM
     * default zone when not set).
     */
    ZoneId getTimeZone();

    String getDataProductAdditionalPropertiesRegex();

    Optional<BDDataProductDomainRes> findDataProductDomain(String domainName);

    DomainTeamInheritanceMode getDomainTeamInheritanceMode();

    boolean isMissingDomainBlocksPublication();
}
