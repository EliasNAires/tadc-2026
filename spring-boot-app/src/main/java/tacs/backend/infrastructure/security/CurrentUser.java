package tacs.backend.infrastructure.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * Inyecta el {@code User} de dominio ya cargado por el filtro, sin volver a consultar la base.
 *
 * <p>Atajo de {@code @AuthenticationPrincipal(expression = "user")} sobre {@link UserPrincipal}.
 */
@Target({ElementType.PARAMETER, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal(expression = "user")
public @interface CurrentUser {
}
