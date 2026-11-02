package tacs.backend.domain.port;

import java.util.List;

import tacs.backend.domain.model.HttpClientMetric;

public interface HttpClientMetrics {

	List<HttpClientMetric> list();
}
