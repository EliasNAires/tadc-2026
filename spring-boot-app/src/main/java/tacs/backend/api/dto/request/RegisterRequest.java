package tacs.backend.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
	@NotBlank String username,
	@NotBlank @Size(min = 3) String password,
	@NotBlank @Pattern(regexp = "^\\+[1-9]\\d{6,14}$") String phone,
	@NotBlank @Email String email
) {
}
