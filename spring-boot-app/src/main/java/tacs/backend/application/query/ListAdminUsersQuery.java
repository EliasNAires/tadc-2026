package tacs.backend.application.query;

import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.Role;

public record ListAdminUsersQuery(String q, Role role, Pagination pagination) {
}
