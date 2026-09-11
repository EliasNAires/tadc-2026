package tacs.backend.application.service;

import org.springframework.stereotype.Service;

import tacs.backend.application.command.AssignUserRoleCommand;
import tacs.backend.application.query.ListAdminUsersQuery;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Service
public class AdminUsersService {

	private final UserRepository userRepository;

	public AdminUsersService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	public PagedList<User> list(ListAdminUsersQuery query) {
		return userRepository.search(query.q(), query.role(), query.pagination());
	}

	public User assignRole(AssignUserRoleCommand command) {
		Role nextRole = Role.parse(command.role());
		User target = userRepository.findById(command.targetId())
			.orElseThrow(() -> new DomainException(
				"USER_NOT_FOUND",
				"No se encontró el usuario solicitado.",
				404
			));

		if (target.hasId(command.actorId()) && !target.hasRole(nextRole)) {
			throw new DomainException(
				"CANNOT_CHANGE_OWN_ROLE",
				"No podés cambiar tu propio permiso.",
				409
			);
		}
		if (target.hasRole(nextRole)) {
			return target;
		}
		target.setRole(nextRole);
		return userRepository.save(target);
	}
}
