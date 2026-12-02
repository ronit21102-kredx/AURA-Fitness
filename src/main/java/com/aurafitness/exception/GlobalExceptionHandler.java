package com.aurafitness.exception;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CoachingException.class)
    public ResponseEntity<ApiError> handleCoaching(CoachingException exception, HttpServletRequest request) {
        return error(exception.getStatus(), exception.getCode(), exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(InvalidCredentialsException exception, HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ProfileAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleProfileExists(ProfileAlreadyExistsException exception, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "PROFILE_ALREADY_EXISTS", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ProfileNotFoundException.class)
    public ResponseEntity<ApiError> handleProfileNotFound(ProfileNotFoundException exception, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "PROFILE_NOT_FOUND", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ProfileRoleMismatchException.class)
    public ResponseEntity<ApiError> handleProfileRoleMismatch(ProfileRoleMismatchException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "PROFILE_ROLE_MISMATCH", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(DuplicateOrganizationSlugException.class)
    public ResponseEntity<ApiError> handleDuplicateSlug(
            DuplicateOrganizationSlugException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.CONFLICT, "ORGANIZATION_SLUG_EXISTS", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(DuplicateUserEmailException.class)
    public ResponseEntity<ApiError> handleDuplicateUser(
            DuplicateUserEmailException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.CONFLICT, "USER_EMAIL_EXISTS", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(
            UserNotFoundException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(OrganizationNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(
            OrganizationNotFoundException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidOrganizationTimezoneException.class)
    public ResponseEntity<ApiError> handleInvalidTimezone(
            InvalidOrganizationTimezoneException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_TIMEZONE", exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new TreeMap<>();
        exception.getBindingResult().getFieldErrors().forEach(fieldError ->
                fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage())
        );
        return error(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "One or more request fields are invalid",
                request,
                fieldErrors
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_PATH_PARAMETER", "Path parameter has an invalid value", request, Map.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST_BODY", "Request body is missing or malformed", request, Map.of());
    }

    private ResponseEntity<ApiError> error(
            HttpStatus status,
            String code,
            String message,
            HttpServletRequest request,
            Map<String, String> fieldErrors
    ) {
        ApiError body = new ApiError(
                Instant.now(),
                status.value(),
                code,
                message,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(status).body(body);
    }
}
