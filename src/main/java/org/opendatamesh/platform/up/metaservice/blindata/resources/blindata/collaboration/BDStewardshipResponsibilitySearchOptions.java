package org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration;

/**
 * Query parameters of {@code GET /api/v1/stewardship/responsibilities}. Field names are the API parameter names.
 */
public class BDStewardshipResponsibilitySearchOptions {
    private String userUuid;
    private String stewardshipRoleUuid;
    private String resourceType;
    private String resourceIdentifier;

    public String getUserUuid() {
        return userUuid;
    }

    public void setUserUuid(String userUuid) {
        this.userUuid = userUuid;
    }

    public String getStewardshipRoleUuid() {
        return stewardshipRoleUuid;
    }

    public void setStewardshipRoleUuid(String stewardshipRoleUuid) {
        this.stewardshipRoleUuid = stewardshipRoleUuid;
    }

    public String getResourceType() {
        return resourceType;
    }

    public void setResourceType(String resourceType) {
        this.resourceType = resourceType;
    }

    public String getResourceIdentifier() {
        return resourceIdentifier;
    }

    public void setResourceIdentifier(String resourceIdentifier) {
        this.resourceIdentifier = resourceIdentifier;
    }
}
