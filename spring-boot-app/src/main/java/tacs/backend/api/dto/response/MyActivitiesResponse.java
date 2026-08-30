package tacs.backend.api.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "MyActivitiesResponse", description = "Actividades del usuario autenticado")
public record MyActivitiesResponse(
	@Schema(description = "Elementos de la pagina; vacio si no hubo coincidencias")
	List<MyActivityItemResponse> items
) {
}
