package tacs.backend.api.dto.response;

public record WeatherCachesResponse(
	WeatherCacheRatioResponse current,
	WeatherCacheRatioResponse legacy
) {
}
