package tacs.backend.domain.model;

import java.math.BigDecimal;

public record Location(
	String name,
	BigDecimal latitude,
	BigDecimal longitude
) {
}
