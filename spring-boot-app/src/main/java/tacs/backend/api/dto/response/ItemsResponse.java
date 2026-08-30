package tacs.backend.api.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ItemsResponse", description = "Coleccion sin paginar")
public record ItemsResponse<T>(
	@Schema(description = "Elementos devueltos; vacio si no hubo coincidencias")
	List<T> items
) {
}
