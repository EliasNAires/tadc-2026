package tacs.backend.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.LoginRequest;
import tacs.backend.api.dto.request.SignupRequest;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.api.dto.response.TokenResponse;
import tacs.backend.api.mapper.AuthMapper;
import tacs.backend.application.command.LoginUserCommand;
import tacs.backend.application.command.SignupUserCommand;
import tacs.backend.application.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/signup")
	@SecurityRequirements
	@Operation(summary = "Registrar un usuario nuevo y emitir su JWT")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "Usuario creado; se devuelve el JWT"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "USER_ALREADY_EXISTS",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<TokenResponse> signup(@Valid @RequestBody SignupRequest request) {
		var result = authService.signup(new SignupUserCommand(request.email(), request.password()));
		return ResponseEntity.status(HttpStatus.CREATED).body(AuthMapper.toTokenResponse(result));
	}

	@PostMapping("/login")
	@SecurityRequirements
	@Operation(summary = "Autenticar con email y password, y emitir el JWT")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Credenciales validas; se devuelve el JWT"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		var result = authService.login(new LoginUserCommand(request.email(), request.password()));
		return ResponseEntity.ok(AuthMapper.toTokenResponse(result));
	}
}
