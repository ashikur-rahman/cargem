package com.cargem.platform.internal.web;

import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.api.error.FieldError;
import com.cargem.platform.api.error.ProblemDetail;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

/**
 * Translates every exception into an RFC 9457 problem detail. No stack trace, SQL, or internal
 * message ever reaches the client; unexpected failures are logged with the request id for
 * correlation and return a generic message.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private static final String REQUEST_ID = "requestId";

  @ExceptionHandler(DomainException.class)
  public ResponseEntity<ProblemDetail> handleDomain(DomainException ex, HttpServletRequest req) {
    ErrorCode code = ex.errorCode();
    return build(code, ex.getMessage(), req, List.of());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleValidation(
      MethodArgumentNotValidException ex, HttpServletRequest req) {
    List<FieldError> errors =
        ex.getBindingResult().getFieldErrors().stream()
            .map(fe -> new FieldError(fe.getField(), safeMessage(fe.getDefaultMessage())))
            .toList();
    return build(ErrorCode.VALIDATION_FAILED, null, req, errors);
  }

  @ExceptionHandler(BindException.class)
  public ResponseEntity<ProblemDetail> handleBind(BindException ex, HttpServletRequest req) {
    List<FieldError> errors =
        ex.getFieldErrors().stream()
            .map(fe -> new FieldError(fe.getField(), safeMessage(fe.getDefaultMessage())))
            .toList();
    return build(ErrorCode.VALIDATION_FAILED, null, req, errors);
  }

  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class
  })
  public ResponseEntity<ProblemDetail> handleMalformed(Exception ex, HttpServletRequest req) {
    return build(ErrorCode.MALFORMED_REQUEST, null, req, List.of());
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ProblemDetail> handleAccessDenied(
      AccessDeniedException ex, HttpServletRequest req) {
    // Authentication failures are handled by the security entry point; this is authorisation.
    return build(ErrorCode.FORBIDDEN, null, req, List.of());
  }

  @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
  public ResponseEntity<ProblemDetail> handleAuthentication(
      org.springframework.security.core.AuthenticationException ex, HttpServletRequest req) {
    return build(ErrorCode.UNAUTHENTICATED, null, req, List.of());
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ResponseEntity<ProblemDetail> handleOptimisticLock(
      OptimisticLockingFailureException ex, HttpServletRequest req) {
    return build(ErrorCode.VERSION_CONFLICT, null, req, List.of());
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ProblemDetail> handleIntegrity(
      DataIntegrityViolationException ex, HttpServletRequest req) {
    // A constraint we did not anticipate. Never expose the SQL; log it.
    log.warn("Unmapped data integrity violation requestId={}", requestId(req), ex);
    return build(ErrorCode.INTERNAL_ERROR, null, req, List.of());
  }

  @ExceptionHandler(NoHandlerFoundException.class)
  public ResponseEntity<ProblemDetail> handleNoHandler(
      NoHandlerFoundException ex, HttpServletRequest req) {
    return build(ErrorCode.NOT_FOUND, null, req, List.of());
  }

  /**
   * A verb the path does not support, e.g. POST on a read-only catalog.
   *
   * <p>Spring throws this rather than routing, so without an explicit handler it falls into the
   * catch-all and returns 500 — a wrong-verb probe then looks like a server fault, pollutes the
   * error log, and hides the real answer (405, or 403 when the path is protected).
   */
  @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleMethodNotSupported(
      org.springframework.web.HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
    return build(ErrorCode.METHOD_NOT_ALLOWED, null, req, List.of());
  }

  @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleMediaTypeNotSupported(
      org.springframework.web.HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
    return build(ErrorCode.MALFORMED_REQUEST, "Unsupported content type", req, List.of());
  }

  @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
  public ResponseEntity<ProblemDetail> handleNoResource(
      org.springframework.web.servlet.resource.NoResourceFoundException ex,
      HttpServletRequest req) {
    return build(ErrorCode.NOT_FOUND, null, req, List.of());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest req) {
    log.error("Unhandled exception requestId={}", requestId(req), ex);
    return build(ErrorCode.INTERNAL_ERROR, null, req, List.of());
  }

  private ResponseEntity<ProblemDetail> build(
      ErrorCode code, String detail, HttpServletRequest req, List<FieldError> errors) {
    ProblemDetail body =
        ProblemDetail.of(code, detail, req.getRequestURI(), requestId(req), errors);
    return ResponseEntity.status(HttpStatus.valueOf(code.status()))
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(body);
  }

  private static String requestId(HttpServletRequest req) {
    Object id = req.getAttribute(REQUEST_ID);
    return id == null ? null : id.toString();
  }

  private static String safeMessage(String message) {
    // Jakarta Validation messages are developer-authored and safe; fall back defensively.
    return message == null || message.isBlank() ? "is invalid" : message;
  }
}
