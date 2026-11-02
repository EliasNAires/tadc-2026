package tacs.backend.api.dto.response;

import java.util.List;

public record HttpClientStatusHistoryResponse(List<HttpClientStatusPointResponse> points) {
}
