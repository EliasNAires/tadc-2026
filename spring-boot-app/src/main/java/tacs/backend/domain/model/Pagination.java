package tacs.backend.domain.model;

import java.util.List;

import tacs.backend.domain.DomainException;

/** Página 0-based para listados. Encapsula validación y el offset de persistencia. */
public record Pagination(int page, int size) {

	public Pagination {
		if (page < 0 || size < 1) {
			throw new DomainException(
				"INVALID_QUERY_PARAMETER",
				"Uno o más parámetros de búsqueda son inválidos.",
				400
			);
		}
	}

	public long skip() {
		return (long) page * size;
	}

	public int limit() {
		return size;
	}

	public int totalPages(long total) {
		return total == 0 ? 0 : (int) Math.ceil((double) total / size);
	}

	public <T> List<T> slice(List<T> all) {
		int from = (int) Math.min(skip(), all.size());
		int to = Math.min(from + limit(), all.size());
		return all.subList(from, to);
	}

	public <T> PagedList<T> paginate(List<T> all) {
		return new PagedList<>(slice(all), this, all.size());
	}
}
