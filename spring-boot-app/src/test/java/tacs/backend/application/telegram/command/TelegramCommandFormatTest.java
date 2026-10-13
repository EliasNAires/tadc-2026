package tacs.backend.application.telegram.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class TelegramCommandFormatTest {

	@Test
	void formatInstant_muestraHoraDeBuenosAiresSinUtc() {
		// 12:00Z = 09:00 de Buenos Aires (ADR-047)
		String text = TelegramCommand.formatInstant(Instant.parse("2026-11-14T12:00:00Z"));

		assertThat(text).isEqualTo("2026-11-14 09:00 hs");
		assertThat(text).doesNotContain("UTC");
	}

	@Test
	void formatInstant_cambiaDeDiaSegunBuenosAires() {
		// 01:00Z del 15/11 = 22:00 del 14/11 en Buenos Aires
		assertThat(TelegramCommand.formatInstant(Instant.parse("2026-11-15T01:00:00Z")))
			.isEqualTo("2026-11-14 22:00 hs");
	}
}
