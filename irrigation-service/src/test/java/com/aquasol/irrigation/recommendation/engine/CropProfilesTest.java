package com.aquasol.irrigation.recommendation.engine;

import com.aquasol.irrigation.config.RecommendationPolicyProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CropProfilesTest {

    @Test
    void findsACropWhateverTheCaseAccentsOrLanguage() {
        assertThat(CropProfiles.find("Tomate")).map(CropProfiles.CropProfile::label).contains("Tomate");
        assertThat(CropProfiles.find("  tomato ")).map(CropProfiles.CropProfile::label).contains("Tomate");
        assertThat(CropProfiles.find("Blé tendre")).map(CropProfiles.CropProfile::label).contains("Blé");
        assertThat(CropProfiles.find("MAIS")).map(CropProfiles.CropProfile::label).contains("Maïs");
    }

    @Test
    void unknownOrMissingCropHasNoProfile() {
        assertThat(CropProfiles.find("Safran")).isEmpty();
        assertThat(CropProfiles.find("Tomatillo")).isEmpty(); // pas un simple prefixe
        assertThat(CropProfiles.find(null)).isEmpty();
        assertThat(CropProfiles.find("  ")).isEmpty();
    }

    @Test
    void policyIsAdaptedToTheCropWithoutChangingTheGeneralSettings() {
        RecommendationPolicyProperties general = new RecommendationPolicyProperties();
        general.setSoilMoistureThresholdPercent(new BigDecimal("30"));
        general.setMillimetersPerMoistureDeficitPoint(BigDecimal.ONE);
        general.setPumpFlowLitersPerMinute(BigDecimal.TEN);

        RecommendationPolicyProperties olive = general.forCrop("Olivier");

        assertThat(olive.getSoilMoistureThresholdPercent()).isEqualByComparingTo("20");
        assertThat(olive.getMillimetersPerMoistureDeficitPoint()).isEqualByComparingTo("0.6");
        assertThat(olive.getPumpFlowLitersPerMinute()).isEqualByComparingTo("10");
        assertThat(general.getSoilMoistureThresholdPercent()).isEqualByComparingTo("30");
        assertThat(general.forCrop("Safran")).isSameAs(general);
    }

    @Test
    void withoutAGeneralThresholdNoCropThresholdIsInvented() {
        RecommendationPolicyProperties unconfigured = new RecommendationPolicyProperties();

        assertThat(unconfigured.forCrop("Tomate").getSoilMoistureThresholdPercent()).isNull();
    }
}
