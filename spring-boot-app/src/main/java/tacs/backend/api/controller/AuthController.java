package tacs.backend.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import tacs.backend.api.dto.request.LoginRequest;
import tacs.backend.api.dto.request.RegisterRequest;
import tacs.backend.api.dto.response.TokenResponse;
import tacs.backend.api.mapper.AuthMapper;
import tacs.backend.application.command.LoginUserCommand;
import tacs.backend.application.command.RegisterUserCommand;
import tacs.backend.application.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
		var result = authService.register(new RegisterUserCommand(
			request.username(),
			request.password(),
			request.phone(),
			request.email()
		));
		return ResponseEntity.status(HttpStatus.CREATED).body(AuthMapper.toTokenResponse(result));
	}

	@PostMapping("/login")
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		var result = authService.login(new LoginUserCommand(request.username(), request.password()));
		return ResponseEntity.ok(AuthMapper.toTokenResponse(result));
	}
}
