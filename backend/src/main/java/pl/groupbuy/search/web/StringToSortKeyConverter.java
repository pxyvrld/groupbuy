package pl.groupbuy.search.web;

import java.util.Locale;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Reads the {@code sort} parameter as written in docs/api.md ({@code distance}, {@code deadline},
 * {@code newest}), ignoring case. An unknown value fails conversion, which gives 400
 * {@code VALIDATION_ERROR} for the {@code sort} parameter.
 */
@Component
public class StringToSortKeyConverter implements Converter<String, SortKey> {

    @Override
    public SortKey convert(String source) {
        return SortKey.valueOf(source.strip().toUpperCase(Locale.ROOT));
    }
}
