package pl.groupbuy.common.web;

import java.util.List;

/**
 * One page of results ({@code Page<T>} in docs/api.md).
 *
 * @param page          zero-based page number
 * @param size          requested page size
 * @param totalElements number of all results, on every page
 */
public record PageDto<T>(List<T> content, int page, int size, long totalElements) {
}
