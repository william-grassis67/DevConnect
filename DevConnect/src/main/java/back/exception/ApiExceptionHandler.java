package back.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> details = exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        error -> error.getDefaultMessage() == null ? "Valor inválido." : error.getDefaultMessage(),
                        (first, ignored) -> first,
                        LinkedHashMap::new
                ));
        return response(HttpStatus.BAD_REQUEST, "validation_error", "Dados inválidos.", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableRequest() {
        return response(HttpStatus.BAD_REQUEST, "invalid_request", "Corpo da requisição inválido.", Map.of());
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    public ResponseEntity<ApiError> handleInvalidRegistration(InvalidRegistrationException exception) {
        return response(HttpStatus.BAD_REQUEST, "invalid_registration", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DuplicateUserException.class)
    public ResponseEntity<ApiError> handleDuplicateUser(DuplicateUserException exception) {
        return response(HttpStatus.CONFLICT, "user_conflict", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataConflict() {
        return response(HttpStatus.CONFLICT, "user_conflict", "Email ou nome de usuário já cadastrado.", Map.of());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiError> handleBadCredentials() {
        return response(HttpStatus.UNAUTHORIZED, "unauthorized", "Email ou senha incorretos.", Map.of());
    }

    @ExceptionHandler(InvalidUserRequestException.class)
    public ResponseEntity<ApiError> handleInvalidUserRequest(InvalidUserRequestException exception) {
        return response(HttpStatus.BAD_REQUEST, "invalid_user_request", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(InvalidAvatarException.class)
    public ResponseEntity<ApiError> handleInvalidAvatar(InvalidAvatarException exception) {
        return response(HttpStatus.BAD_REQUEST, "invalid_avatar", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(UserNotFoundException exception) {
        return response(HttpStatus.NOT_FOUND, "not_found", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleUploadTooLarge() {
        return response(HttpStatus.PAYLOAD_TOO_LARGE, "avatar_too_large", "A foto deve ter no máximo 5 MB.", Map.of());
    }

    @ExceptionHandler(AvatarStorageException.class)
    public ResponseEntity<ApiError> handleAvatarStorageFailure() {
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "avatar_storage_error",
                "Não foi possível acessar o armazenamento de fotos.", Map.of());
    }

    private ResponseEntity<ApiError> response(
            HttpStatus status,
            String code,
            String message,
            Map<String, String> details) {
        return ResponseEntity.status(status).body(new ApiError(code, message, details));
    }
}
