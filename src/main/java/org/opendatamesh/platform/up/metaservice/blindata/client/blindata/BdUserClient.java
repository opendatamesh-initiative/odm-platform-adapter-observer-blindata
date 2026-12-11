package org.opendatamesh.platform.up.metaservice.blindata.client.blindata;

import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDTeamRes;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.exceptions.BlindataClientException;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.exceptions.BlindataClientResourceMappingException;

import java.util.Optional;

public interface BdUserClient {
    Optional<BDShortUserRes> getBlindataUser(String username) throws BlindataClientException, BlindataClientResourceMappingException;

    /**
     * The team with the given code, or empty when Blindata does not know it (HTTP 404).
     */
    Optional<BDTeamRes> getTeam(String code) throws BlindataClientException, BlindataClientResourceMappingException;
}
