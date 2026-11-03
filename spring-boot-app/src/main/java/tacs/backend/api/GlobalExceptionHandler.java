package tacs.backend.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.domain.DomainException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(DomainException.class)
	public ResponseEntity<ApiErrorResponse> handleDomain(DomainException ex, HttpServletRequest request) {
		return clientError(request, ex.getHttpStatus(), ex.getCode(), ex.getMessage());
	}

	@ExceptionHandler({
		MethodArgumentNotValidException.class,
		HttpMessageNotReadableException.class
	})
	public ResponseEntity<ApiErrorResponse> handleValidation(Exception ex, HttpServletRequest request) {
		return clientError(request, HttpStatus.BAD_REQUEST.value(), "VALIDATION_ERROR", "La solicitud contiene datos inválidos.");
	}

	@ExceptionHandler({
		MethodArgumentTypeMismatchException.class,
		MissingServletRequestParameterException.class
	})
	public ResponseEntity<ApiErrorResponse> handleInvalidQuery(Exception ex, HttpServletRequest request) {
		return clientError(request, HttpStatus.BAD_REQUEST.value(), "INVALID_QUERY_PARAMETER", "Uno o más parámetros de búsqueda son inválidos.");
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleNotFound(NoResourceFoundException ex, HttpServletRequest request) {
		return clientError(request, HttpStatus.NOT_FOUND.value(), "NOT_FOUND", "Recurso no encontrado.");
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
		log.error("Error no anticipado: {}", ex.getMessage(), ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
			.body(new ApiErrorResponse("INTERNAL_ERROR", "Ocurrió un error interno."));
	}

	private static ResponseEntity<ApiErrorResponse> clientError(HttpServletRequest request, int status, String code, String message) {
		log.warn("{} {} -> {} {}: {}", request.getMethod(), request.getRequestURI(), status, code, message);
		return ResponseEntity.status(status).body(new ApiErrorResponse(code, message));
	}
}
