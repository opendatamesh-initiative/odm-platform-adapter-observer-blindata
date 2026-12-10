package org.opendatamesh.platform.up.metaservice.blindata.client.blindata;

import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.exceptions.BlindataClientException;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.exceptions.BlindataClientResourceMappingException;

import java.util.List;

public interface BdStewardshipClient {

    /**
     * Responsibilities (active or ended) of a user with a role on a data product.
     */
    List<BDStewardshipResponsibilityRes> getDataProductResponsibilities(String userUuid, String roleUuid, String resourceIdentifier) throws BlindataClientException, BlindataClientResourceMappingException;

    BDStewardshipResponsibilityRes createResponsibility(BDStewardshipResponsibilityRes responsibilityRes) throws BlindataClientException, BlindataClientResourceMappingException;

    BDStewardshipResponsibilityRes updateResponsibility(BDStewardshipResponsibilityRes responsibilityRes) throws BlindataClientException, BlindataClientResourceMappingException;

    BDStewardshipRoleRes getRole(String roleUuid) throws BlindataClientException, BlindataClientResourceMappingException;

    /**
     * Stewardship roles whose name contains the given text (case-insensitive, as the API search does).
     */
    List<BDStewardshipRoleRes> searchRoles(String search) throws BlindataClientException, BlindataClientResourceMappingException;

}
