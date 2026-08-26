package tacs.backend.infrastructure.notification;

import org.springframework.stereotype.Component;

import tacs.backend.domain.model.Notification;
import tacs.backend.domain.port.NotificationChannel;

/**
 * Canal in-app: la notificación ya está persistida; el listado API la expone.
 * El estado SENT lo marca {@link tacs.backend.application.service.NotificationService} tras los canales.
 */
@Component
public class InAppChannel implements NotificationChannel {

	@Override
	public void deliver(Notification notification) {
		// In-app delivery is persistence + API listing; no extra side effect.
	}
}
