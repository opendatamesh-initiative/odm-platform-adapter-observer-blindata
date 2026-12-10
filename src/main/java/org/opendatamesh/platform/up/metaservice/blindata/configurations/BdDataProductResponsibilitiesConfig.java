package org.opendatamesh.platform.up.metaservice.blindata.configurations;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How the roles of the {@code info.team.members[]} of a data product descriptor are resolved to Blindata stewardship
 * roles.
 * <ul>
 *     <li>{@code blindata.dataProducts.roleMapping}: descriptor role to stewardship role UUID. Keys are compared
 *     case-insensitively, ignoring every character that is not a letter, a digit, {@code -} or {@code .} (Spring
 *     removes them from map keys written without the {@code [...]} bracket notation).</li>
 *     <li>{@code blindata.dataProducts.roleMatchByName}: when no mapping applies, use the stewardship role whose name
 *     equals the descriptor role, ignoring case.</li>
 * </ul>
 */
@Component
@ConfigurationProperties(prefix = "blindata.data-products")
public class BdDataProductResponsibilitiesConfig {

    private Map<String, String> roleMapping = new LinkedHashMap<>();

    private boolean roleMatchByName = true;

    public Map<String, String> getRoleMapping() {
        return roleMapping;
    }

    public void setRoleMapping(Map<String, String> roleMapping) {
        this.roleMapping = roleMapping == null ? new LinkedHashMap<>() : roleMapping;
    }

    public boolean isRoleMatchByName() {
        return roleMatchByName;
    }

    public void setRoleMatchByName(boolean roleMatchByName) {
        this.roleMatchByName = roleMatchByName;
    }
}
