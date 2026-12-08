package pl.groupbuy.search.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class StringToSortKeyConverterTest {

    private final StringToSortKeyConverter converter = new StringToSortKeyConverter();

    @ParameterizedTest
    @CsvSource({"distance, DISTANCE", "deadline, DEADLINE", "newest, NEWEST", "NEWEST, NEWEST", "' Deadline ', DEADLINE"})
    void readsValuesFromApiIgnoringCase(String value, SortKey expected) {
        assertThat(converter.convert(value)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"price", "", "distance,asc"})
    void rejectsUnknownValues(String value) {
        assertThatIllegalArgumentException().isThrownBy(() -> converter.convert(value));
    }
}
