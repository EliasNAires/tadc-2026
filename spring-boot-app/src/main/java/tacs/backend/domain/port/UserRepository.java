package tacs.backend.domain.port;

import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;

/**
 * Puerto de persistencia de usuarios.
 *
 * <p>No expone búsquedas por {@code username} ni por {@code phone}: ninguno de los dos identifica
 * a un usuario (ADR-039), y ofrecerlos invitaría a usarlos como si lo hicieran.
 */
public interface UserRepository {

	User save(User user);

	/**
	 * Alta de un usuario nuevo. La unicidad del email la garantiza la base (índice único), no un
	 * chequeo previo: si otro alta con el mismo email ganó la carrera, lanza
	 * {@code USER_ALREADY_EXISTS} (409).
	 */
	User create(User user);

	Optional<User> findById(UUID id);

	Optional<User> findByEmail(String email);

	Optional<User> findByTelegramChatId(long telegramChatId);

	boolean existsByEmail(String email);

	long count();

	/**
	 * Listado admin: substring case-insensitive de email o username, filtro opcional de role,
	 * orden username ascendente. No es búsqueda de identidad (ADR-039).
	 */
	PagedList<User> search(String q, Role role, Pagination pagination);
}
