package org.opendatamesh.platform.up.metaservice.blindata.configurations;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ByteArrayResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BdDataProductResponsibilitiesConfigTest {

    private static final String PREFIX = "blindata.data-products";

    private BdDataProductResponsibilitiesConfig bind(PropertySource<?> source) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(source);
        ConfigurationPropertySources.attach(environment);
        return Binder.get(environment)
                .bind(PREFIX, BdDataProductResponsibilitiesConfig.class)
                .orElseGet(BdDataProductResponsibilitiesConfig::new);
    }

    private PropertySource<?> yaml(String content) throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("test", new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)));
        return sources.get(0);
    }

    @Test
    void defaults() {
        BdDataProductResponsibilitiesConfig config = bind(new MapPropertySource("empty", Map.of()));
        assertThat(config.getRoleMapping()).isEmpty();
        assertThat(config.isRoleMatchByName()).isTrue();
        assertThat(config.getTimeZone()).isEmpty();
        assertThat(config.getZoneId()).isEqualTo(ZoneId.systemDefault());
    }

    @Test
    void bindsTimeZone() throws IOException {
        BdDataProductResponsibilitiesConfig config = bind(yaml(
                "blindata:\n" +
                "  dataProducts:\n" +
                "    timeZone: \" Europe/Rome \"\n"));
        assertThat(config.getTimeZone()).isEqualTo("Europe/Rome");
        assertThat(config.getZoneId()).isEqualTo(ZoneId.of("Europe/Rome"));
    }

    @Test
    void emptyTimeZoneIsTheJvmDefaultZone() throws IOException {
        BdDataProductResponsibilitiesConfig config = bind(yaml(
                "blindata:\n" +
                "  dataProducts:\n" +
                "    timeZone: \"\"\n"));
        assertThat(config.getZoneId()).isEqualTo(ZoneId.systemDefault());
    }

    @Test
    void invalidTimeZoneFailsTheBinding() {
        assertThatThrownBy(() -> bind(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                Map.of("BLINDATA_DATAPRODUCTS_TIMEZONE", "Mars/Olympus"))))
                .isInstanceOf(BindException.class)
                .hasStackTraceContaining("Invalid blindata.dataProducts.timeZone: 'Mars/Olympus' is not a valid time zone id");
    }

    @Test
    void bindsCamelCaseYaml() throws IOException {
        BdDataProductResponsibilitiesConfig config = bind(yaml(
                "blindata:\n" +
                "  dataProducts:\n" +
                "    roleMatchByName: false\n" +
                "    roleMapping:\n" +
                "      owner: owner-uuid\n" +
                "      \"data steward\": steward-uuid\n" +
                "      \"[technical owner]\": tech-uuid\n"));
        assertThat(config.isRoleMatchByName()).isFalse();
        // Spring drops the space of a key without brackets; the observer compares keys ignoring it
        assertThat(config.getRoleMapping())
                .containsEntry("owner", "owner-uuid")
                .containsEntry("datasteward", "steward-uuid")
                .containsEntry("technical owner", "tech-uuid");
    }

    @Test
    void bindsEnvironmentVariables() {
        BdDataProductResponsibilitiesConfig config = bind(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                Map.of(
                        "BLINDATA_DATAPRODUCTS_ROLEMATCHBYNAME", "false",
                        "BLINDATA_DATAPRODUCTS_ROLEMAPPING_DATASTEWARD", "steward-uuid")));
        assertThat(config.isRoleMatchByName()).isFalse();
        assertThat(config.getRoleMapping()).containsEntry("datasteward", "steward-uuid");
    }
}
