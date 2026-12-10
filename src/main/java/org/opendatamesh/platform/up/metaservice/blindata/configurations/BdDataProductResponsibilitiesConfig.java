package org.opendatamesh.platform.up.metaservice.blindata.configurations;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How the {@code info.team.members[]} of a data product descriptor become Blindata stewardship responsibilities.
 * <ul>
 *     <li>{@code blindata.dataProducts.roleMapping}: descriptor role to stewardship role UUID. Keys are compared
 *     case-insensitively, ignoring every character that is not a letter, a digit, {@code -} or {@code .} (Spring
 *     removes them from map keys written without the {@code [...]} bracket notation).</li>
 *     <li>{@code blindata.dataProducts.roleMatchByName}: when no mapping applies, use the stewardship role whose name
 *     equals the descriptor role, ignoring case.</li>
 *     <li>{@code blindata.dataProducts.timeZone}: the zone of the {@code dateIn} / {@code dateOut} days (a
 *     {@link ZoneId}, e.g. {@code Europe/Rome}). Empty: the JVM default zone. An invalid zone fails the startup.</li>
 * </ul>
 */
@Component
@ConfigurationProperties(prefix = "blindata.data-products")
public class BdDataProductResponsibilitiesConfig {

    private Map<String, String> roleMapping = new LinkedHashMap<>();

    private boolean roleMatchByName = true;

    private String timeZone = "";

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

    public String getTimeZone() {
        return timeZone;
    }

    /**
     * @throws IllegalArgumentException when the value is not a valid {@link ZoneId}: the binding of
     *                                  {@code blindata.dataProducts.timeZone} fails and the application does not start
     */
    public void setTimeZone(String timeZone) {
        String value = timeZone == null ? "" : timeZone.trim();
        if (StringUtils.hasText(value)) {
            try {
                ZoneId.of(value);
            } catch (DateTimeException e) {
                throw new IllegalArgumentException(String.format(
                        "Invalid blindata.dataProducts.timeZone: '%s' is not a valid time zone id (e.g. Europe/Rome, UTC, +01:00); leave it empty to use the JVM default zone. %s",
                        value, e.getMessage()), e);
            }
        }
        this.timeZone = value;
    }

    /**
     * The configured zone, or the JVM default zone when {@code timeZone} is empty.
     */
    public ZoneId getZoneId() {
        return StringUtils.hasText(timeZone) ? ZoneId.of(timeZone) : ZoneId.systemDefault();
    }
}
