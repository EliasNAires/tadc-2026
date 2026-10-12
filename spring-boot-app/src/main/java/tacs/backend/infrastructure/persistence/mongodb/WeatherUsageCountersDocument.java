package tacs.backend.infrastructure.persistence.mongodb;

import java.util.HashMap;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "weatherUsageCounters")
public class WeatherUsageCountersDocument {

	public static final String PLATFORM_ID = "platform";

	@Id
	private String id;
	private long total;
	private Map<String, Long> bySource = new HashMap<>();

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public long getTotal() {
		return total;
	}

	public void setTotal(long total) {
		this.total = total;
	}

	public Map<String, Long> getBySource() {
		return bySource;
	}

	public void setBySource(Map<String, Long> bySource) {
		this.bySource = bySource;
	}
}
