package tacs.backend.api.dto.response;

import java.util.List;

public record MyActivitiesResponse(
	List<MyActivityItemResponse> items
) {
}
