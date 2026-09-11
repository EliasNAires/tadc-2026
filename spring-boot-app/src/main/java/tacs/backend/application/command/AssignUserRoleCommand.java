package tacs.backend.application.command;

import java.util.UUID;

public record AssignUserRoleCommand(UUID actorId, UUID targetId, String role) {
}
