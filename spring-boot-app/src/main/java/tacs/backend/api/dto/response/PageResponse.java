package tacs.backend.api.dto.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "PageResponse", description = "Pagina de resultados; el campo total es alias de totalElements")
public record PageResponse<T>(
	@Schema(description = "Elementos de la pagina; vacio si no hubo coincidencias")
	List<T> items,
	@Schema(description = "Numero de pagina solicitada, base 0", example = "0")
	int page,
	@Schema(description = "Tamano de pagina", example = "20")
	int size,
	@Schema(description = "Total de elementos que cumplen el filtro", example = "37")
	long totalElements,
	@Schema(description = "Cantidad total de paginas", example = "2")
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
