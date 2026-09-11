package tacs.backend.api.dto.response;

import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import tacs.backend.domain.model.ActivityStatus;

@Schema(name = "AdminStatisticsResponse", description = "Metricas agregadas de uso de la plataforma")
public record AdminStatisticsResponse(
	@Schema(description = "Total de actividades registradas", example = "142")
	long activitiesTotal,

	@Schema(description = "Actividades con scheduledAt en el dia UTC actual y no canceladas ni finalizadas", example = "38")
	long activitiesActiveToday,

	@Schema(description = "Total de usuarios registrados", example = "891")
	long usersTotal,

	@Schema(description = "Actividades reprogramadas con updatedAt en los ultimos 7 dias UTC", example = "12")
	long rescheduledLast7d,

	@Schema(description = "Conteo por cada valor de Activity.status; las cinco claves siempre presentes")
	Map<ActivityStatus, Long> byStatus,

	@Schema(description = "Total de observaciones de clima persistidas", example = "2847")
	long weatherObservationsTotal,

	@Schema(description = "Total de notificaciones emitidas", example = "1203")
	long notificationsTotal
) {
}
