package org.opendatamesh.platform.up.metaservice.blindata.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.opendatamesh.dpds.model.interfaces.Port;
import org.opendatamesh.dpds.model.interfaces.Promises;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.physical.BDSystemRes;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * System name and technology extracted from {@code promises.platform} with the regexes shipped in
 * {@code application.yml}.
 */
class DataProductPortAssetAnalyzerSystemTest {

    private DataProductPortAssetAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties defaults = yaml.getObject();

        analyzer = new DataProductPortAssetAnalyzer();
        ReflectionTestUtils.setField(analyzer, "systemNameRegex", defaults.getProperty("blindata.systemNameRegex"));
        ReflectionTestUtils.setField(analyzer, "systemTechnologyRegex", defaults.getProperty("blindata.systemTechnologyRegex"));
    }

    @ParameterizedTest(name = "{0} -> name {1}, technology {2}")
    @CsvSource(delimiter = '|', value = {
            // Technology:SystemName, the shape the Blindata Builder writes
            "GoogleBigQuery:Playground  | Playground          | GoogleBigQuery",
            "Snowflake:SALES_DW         | SALES_DW            | Snowflake",
            "AWS Redshift:Redshift - film-rental-sales | Redshift - film-rental-sales | AWS Redshift",
            // Only the first colon splits: the rest belongs to the name
            "BigQuery:project:dataset   | project:dataset     | BigQuery",
            // No colon: the name regex does not match, so the whole value is the name
            "SALES_DW                   | SALES_DW            | SALES_DW",
            // Empty name: no blank system name, the whole value is kept as before
            "Snowflake:                 | Snowflake:          | Snowflake",
    })
    void systemFromPlatformWithShippedDefaults(String platform, String expectedName, String expectedTechnology) {
        BDSystemRes system = systemOf(platform);

        assertThat(system.getName()).isEqualTo(expectedName);
        assertThat(system.getTechnology()).isEqualTo(expectedTechnology);
    }

    private BDSystemRes systemOf(String platform) {
        Promises promises = new Promises();
        promises.setPlatform(platform);
        Port port = new Port();
        port.setPromises(promises);
        return ReflectionTestUtils.invokeMethod(analyzer, "getSystem", port);
    }
}
