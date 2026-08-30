package tacs.backend.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.LoginRequest;
import tacs.backend.api.dto.request.SignupRequest;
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
	public ResponseEntity<TokenResponse> signup(@Valid @RequestBody SignupRequest request) {
		var result = authService.signup(new SignupUserCommand(request.email(), request.password()));
		return ResponseEntity.status(HttpStatus.CREATED).body(AuthMapper.toTokenResponse(result));
	}

	@PostMapping("/login")
	@SecurityRequirements
	@Operation(summary = "Autenticar con email y password, y emitir el JWT")
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		var result = authService.login(new LoginUserCommand(request.email(), request.password()));
		return ResponseEntity.ok(AuthMapper.toTokenResponse(result));
	}
}
