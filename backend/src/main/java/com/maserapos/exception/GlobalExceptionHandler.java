package com.maserapos.exception;

import com.maserapos.company.exception.CompanyAlreadyExistsException;
import com.maserapos.company.exception.CompanyNotFoundException;
import com.maserapos.role.exception.DuplicateRoleNameException;
import com.maserapos.role.exception.RoleCompanyNotFoundException;
import com.maserapos.role.exception.RoleInUseException;
import com.maserapos.role.exception.RoleNotFoundException;
import com.maserapos.user.exception.DuplicateUsernameException;
import com.maserapos.user.exception.InvalidCreatorException;
import com.maserapos.user.exception.InvalidUserRoleException;
import com.maserapos.user.exception.UserCompanyNotFoundException;
import com.maserapos.user.exception.UserNotFoundException;
import com.maserapos.user.exception.UserRoleNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private ResponseEntity<Object> buildResponse(
            HttpStatusCode status,
            String message,
            String path,
            List<FieldValidationError> validationErrors
    ) {
        String error = (status instanceof HttpStatus httpStatus) ? httpStatus.getReasonPhrase() : null;
        return ResponseEntity.status(status).body(
                new CustomErrorResponse(message, Instant.now(), status.value(), error, path, validationErrors)
        );
    }

    private String path(HttpServletRequest request) {
        return request.getRequestURI();
    }

    private String path(WebRequest request) {
        return request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getRequestURI()
                : null;
    }

    // ---- Modül exception'ları ----

    @ExceptionHandler({
            CompanyNotFoundException.class,
            RoleNotFoundException.class,
            RoleCompanyNotFoundException.class,
            UserNotFoundException.class,
            UserCompanyNotFoundException.class,
            UserRoleNotFoundException.class
    })
    ResponseEntity<Object> handleNotFound(RuntimeException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), path(request), null);
    }

    @ExceptionHandler({
            CompanyAlreadyExistsException.class,
            DuplicateRoleNameException.class,
            RoleInUseException.class,
            DuplicateUsernameException.class
    })
    ResponseEntity<Object> handleConflict(RuntimeException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage(), path(request), null);
    }

    @ExceptionHandler({
            InvalidUserRoleException.class,
            InvalidCreatorException.class
    })
    ResponseEntity<Object> handleBadRequest(RuntimeException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), path(request), null);
    }

    // ---- Genel exception'lar ----

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Object> handleResponseStatusException(ResponseStatusException ex, HttpServletRequest request) {
        return buildResponse(ex.getStatusCode(), ex.getReason(), path(request), null);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        List<FieldValidationError> errors = ex.getConstraintViolations().stream()
                .map(v -> new FieldValidationError(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "Doğrulama hatası.", path(request), errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Object> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST,
                "Geçersiz parametre değeri: " + ex.getName(), path(request), null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Veri bütünlüğü ihlali: {}", ex.getMostSpecificCause().getMessage());
        return buildResponse(HttpStatus.CONFLICT,
                "İşlem mevcut verilerle çakışıyor.", path(request), null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Beklenmeyen hata: {}", path(request), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                "Beklenmeyen bir hata oluştu.", path(request), null);
    }

    // ---- Spring MVC standart exception'ları ----

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldValidationError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new FieldValidationError(e.getField(), e.getDefaultMessage()))
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "Doğrulama hatası.", path(request), errors);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, "İstek gövdesi okunamadı.", path(request), null);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        String message = ex instanceof org.springframework.web.ErrorResponse er
                ? er.getBody().getDetail()
                : ex.getMessage();
        return buildResponse(statusCode, message, path(request), null);
    }
}
