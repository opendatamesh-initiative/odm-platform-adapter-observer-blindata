package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.probes_upload;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.BDAdditionalPropertiesRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.internal.quality.QualityCheck;
import org.opendatamesh.platform.up.metaservice.blindata.schema_analyzers.datastoreapi.v1.model.quality.ContractAdditionalPropertiesBuilder;
import org.opendatamesh.platform.up.metaservice.blindata.schema_analyzers.datastoreapi.v1.model.quality.Quality;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContractRuleEnvelopeBuilderTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void mustBeFromDescriptorIsANumberInTheRule() {
        Quality quality = sqlQuality();
        quality.setMustBe(0f);

        JsonNode rule = ruleJson(quality);

        assertThat(rule.get("mustBe").isNumber()).isTrue();
        assertThat(rule.get("mustBe").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void mustBeGreaterOrEqualToFromDescriptorIsANumberInTheRule() {
        Quality quality = sqlQuality();
        quality.setMustBeGreaterOrEqualTo(1f);

        JsonNode rule = ruleJson(quality);

        assertThat(rule.get("mustBeGreaterOrEqualTo").isNumber()).isTrue();
        assertThat(rule.get("mustBeGreaterOrEqualTo").decimalValue()).isEqualByComparingTo("1");
    }

    @Test
    void mustBeBetweenFromDescriptorIsANumberArrayInTheRule() {
        Quality quality = sqlQuality();
        quality.setMustBeBetween(mapper.createArrayNode().add(1).add(5));

        JsonNode bounds = ruleJson(quality).get("mustBeBetween");

        assertThat(bounds.isArray()).isTrue();
        assertThat(bounds).hasSize(2);
        assertThat(bounds.get(0).isNumber()).isTrue();
        assertThat(bounds.get(1).isNumber()).isTrue();
    }

    @Test
    void nonNumericBoundsAreKeptAsText() {
        QualityCheck qualityCheck = new QualityCheck();
        qualityCheck.setAdditionalProperties(new ArrayList<>(List.of(
                additionalProperty("_contract.ruleType", "sql"),
                additionalProperty("_contract.operator", "mustBe"),
                additionalProperty("_contract.bounds", "not-a-number")
        )));

        JsonNode rule = mapper.valueToTree(ContractRuleEnvelopeBuilder.buildRule(qualityCheck));

        assertThat(rule.get("mustBe").isTextual()).isTrue();
        assertThat(rule.get("mustBe").asText()).isEqualTo("not-a-number");
    }

    private Quality sqlQuality() {
        Quality quality = new Quality();
        quality.setType("sql");
        quality.setQuery("SELECT COUNT(*) FROM {object} WHERE {property} IS NULL");
        quality.setUnit("rows");
        return quality;
    }

    /** Runs the descriptor rule through the same path as the observer: additional properties first, then the rule. */
    private JsonNode ruleJson(Quality quality) {
        List<BDAdditionalPropertiesRes> additionalProperties = new ArrayList<>();
        ContractAdditionalPropertiesBuilder.appendContractProperties(quality, additionalProperties);
        QualityCheck qualityCheck = new QualityCheck();
        qualityCheck.setAdditionalProperties(additionalProperties);
        return mapper.valueToTree(ContractRuleEnvelopeBuilder.buildRule(qualityCheck));
    }

    private BDAdditionalPropertiesRes additionalProperty(String name, String value) {
        BDAdditionalPropertiesRes additionalProperty = new BDAdditionalPropertiesRes();
        additionalProperty.setName(name);
        additionalProperty.setValue(value);
        return additionalProperty;
    }
}
