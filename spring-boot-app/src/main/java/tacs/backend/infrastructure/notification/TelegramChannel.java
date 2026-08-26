package tacs.backend.infrastructure.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tacs.backend.domain.model.Notification;
import tacs.backend.domain.port.NotificationChannel;

/**
 * Stub E3 (F-018): canal Telegram. Sin envío real.
 */
@Component
public class TelegramChannel implements NotificationChannel {

	private static final Logger log = LoggerFactory.getLogger(TelegramChannel.class);

	@Override
	public void deliver(Notification notification) {
		log.debug(
			"TelegramChannel stub: skip deliver notification externalId={}",
			notification.getExternalId()
		);
	}
}
