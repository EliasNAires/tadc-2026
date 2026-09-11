package tacs.backend.domain.model;

import java.util.List;

public record PagedList<T>(List<T> items, Pagination pagination, long total) {
}
