package tacs.backend.domain.port;

import tacs.backend.domain.model.Notification;

public interface NotificationChannel {

	void deliver(Notification notification);
}
