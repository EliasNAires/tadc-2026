package tacs.backend.application.command;

public record RegisterUserCommand(
	String username,
	String password,
	String phone,
	String email
) {
}
