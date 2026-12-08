package pl.groupbuy.search.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CampaignSearchServiceTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t"})
    void missingOrBlankPhraseMeansNoFilter(String q) {
        assertThat(CampaignSearchService.containsPattern(q)).isNull();
    }

    @Test
    void phraseIsTrimmedAndMatchedAnywhere() {
        assertThat(CampaignSearchService.containsPattern("  miód ")).isEqualTo("%miód%");
    }

    @Test
    void wildcardsAndEscapeCharacterAreEscaped() {
        assertThat(CampaignSearchService.containsPattern("50%")).isEqualTo("%50\\%%");
        assertThat(CampaignSearchService.containsPattern("usb_c")).isEqualTo("%usb\\_c%");
        assertThat(CampaignSearchService.containsPattern("C:\\dane")).isEqualTo("%C:\\\\dane%");
    }
}
