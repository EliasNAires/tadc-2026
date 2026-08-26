package tacs.backend.api.dto.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PageResponse<T>(
	List<T> items,
	int page,
	int size,
	long totalElements,
	int totalPages
) {

	@JsonProperty("total")
	public long total() {
		return totalElements;
	}

	public static <T> PageResponse<T> of(List<T> allItems, int page, int size) {
		int safePage = Math.max(page, 0);
		int safeSize = Math.max(size, 1);
		long totalElements = allItems.size();
		int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
		int from = Math.min(safePage * safeSize, allItems.size());
		int to = Math.min(from + safeSize, allItems.size());
		return new PageResponse<>(allItems.subList(from, to), safePage, safeSize, totalElements, totalPages);
	}
}
