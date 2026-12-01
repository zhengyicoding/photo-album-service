package com.example.album.web;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.PhotoNotFoundException;
import com.example.album.common.persistence.AlbumInUseException;
import com.example.album.photo.EmptyImageException;
import com.example.album.photo.UnsupportedImageException;
import com.example.album.photo.UploadExpiredException;
import com.example.album.storage.StorageUnavailableException;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Renders every error as RFC 7807 {@code application/problem+json}. Spring's {@link
 * ResponseEntityExceptionHandler} covers the framework errors (415, 405, 404 for unknown paths,
 * type mismatches, ...); this class adds domain errors, field-level validation details, and a
 * catch-all 500 that never leaks exception messages or stack traces.
 *
 * <p>Every problem carries a stable machine-readable {@code code} property.
 */
@RestControllerAdvice
public class ProblemAdvice extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ProblemAdvice.class);

  private static final String RETRY_AFTER_SECONDS = "1";

  /** One invalid field or parameter. */
  public record FieldProblem(String field, String message) {}

  @ExceptionHandler(AlbumNotFoundException.class)
  ProblemDetail albumNotFound(AlbumNotFoundException ex) {
    return problem(HttpStatus.NOT_FOUND, "Album not found", ex.getMessage(), "ALBUM_NOT_FOUND");
  }

  @ExceptionHandler(AlbumInUseException.class)
  ProblemDetail albumInUse(AlbumInUseException ex) {
    return problem(HttpStatus.CONFLICT, "Album has photos", ex.getMessage(), "ALBUM_HAS_PHOTOS");
  }

  @ExceptionHandler(PhotoNotFoundException.class)
  ProblemDetail photoNotFound(PhotoNotFoundException ex) {
    return problem(HttpStatus.NOT_FOUND, "Photo not found", ex.getMessage(), "PHOTO_NOT_FOUND");
  }

  @ExceptionHandler(EmptyImageException.class)
  ProblemDetail emptyImage(EmptyImageException ex) {
    return problem(HttpStatus.BAD_REQUEST, "Empty image", ex.getMessage(), "EMPTY_IMAGE");
  }

  @ExceptionHandler(UnsupportedImageException.class)
  ProblemDetail unsupportedImage(UnsupportedImageException ex) {
    return problem(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "Unsupported image",
        ex.getMessage(),
        "UNSUPPORTED_IMAGE_TYPE");
  }

  /** S3 down or slow (chaos F4): fail fast and tell clients when to retry. */
  @ExceptionHandler(StorageUnavailableException.class)
  ResponseEntity<ProblemDetail> storageUnavailable(StorageUnavailableException ex) {
    log.warn("Storage unavailable: {}", ex.getMessage(), ex.getCause());
    return unavailable("Photo storage is temporarily unavailable", "STORAGE_UNAVAILABLE");
  }

  /** The sweeper abandoned this upload before it could complete; the client may retry. */
  @ExceptionHandler(UploadExpiredException.class)
  ResponseEntity<ProblemDetail> uploadExpired(UploadExpiredException ex) {
    log.warn("{}", ex.getMessage());
    return unavailable("The upload did not finish in time; please retry", "UPLOAD_EXPIRED");
  }

  /**
   * DB unreachable, pool exhausted, or query timed out (chaos F2/F3): fail fast with 503 instead of
   * a generic 500, so clients and load tests can tell overload from bugs.
   */
  @ExceptionHandler({DataAccessResourceFailureException.class, TransientDataAccessException.class})
  ResponseEntity<ProblemDetail> databaseUnavailable(DataAccessException ex) {
    log.warn("Database unavailable: {}", ex.getMessage());
    return unavailable("The database is temporarily unavailable", "DATABASE_UNAVAILABLE");
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail unexpected(Exception ex) {
    log.error("Unhandled exception", ex);
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "Internal error",
        "An unexpected error occurred",
        "INTERNAL_ERROR");
  }

  @Override
  protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<FieldProblem> errors =
        ex.getBindingResult().getFieldErrors().stream()
            .map(e -> new FieldProblem(e.getField(), message(e)))
            .toList();
    return validationFailed(ex, errors, headers, request);
  }

  @Override
  protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<FieldProblem> errors =
        ex.getParameterValidationResults().stream()
            .flatMap(
                r ->
                    r.getResolvableErrors().stream()
                        .map(
                            e ->
                                new FieldProblem(
                                    String.valueOf(r.getMethodParameter().getParameterName()),
                                    message(e))))
            .toList();
    return validationFailed(ex, errors, headers, request);
  }

  @Override
  protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    // Parser messages can echo request content and internal class names; keep them out.
    ProblemDetail body =
        problem(
            HttpStatus.BAD_REQUEST,
            "Malformed request body",
            "Request body is missing or is not valid JSON for this endpoint",
            "MALFORMED_BODY");
    return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
  }

  @Override
  protected ResponseEntity<Object> createResponseEntity(
      @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
    // Give framework-generated problems (415, 405, ...) a code as well.
    if (body instanceof ProblemDetail pd
        && (pd.getProperties() == null || !pd.getProperties().containsKey("code"))) {
      pd.setProperty("code", defaultCode(statusCode));
    }
    return super.createResponseEntity(body, headers, statusCode, request);
  }

  private @Nullable ResponseEntity<Object> validationFailed(
      Exception ex, List<FieldProblem> errors, HttpHeaders headers, WebRequest request) {
    ProblemDetail body =
        problem(
            HttpStatus.BAD_REQUEST,
            "Validation failed",
            "One or more fields are invalid",
            "VALIDATION_FAILED");
    body.setProperty("errors", errors);
    return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
  }

  private static ResponseEntity<ProblemDetail> unavailable(String detail, String code) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
        .body(problem(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable", detail, code));
  }

  private static ProblemDetail problem(
      HttpStatus status, String title, @Nullable String detail, String code) {
    ProblemDetail pd = ProblemDetail.forStatus(status);
    pd.setTitle(title);
    pd.setDetail(detail);
    pd.setProperty("code", code);
    return pd;
  }

  private static String message(MessageSourceResolvable error) {
    String msg = error.getDefaultMessage();
    return msg != null ? msg : "is invalid";
  }

  private static final Map<Integer, String> DEFAULT_CODES =
      Map.of(
          400, "BAD_REQUEST",
          404, "NOT_FOUND",
          405, "METHOD_NOT_ALLOWED",
          406, "NOT_ACCEPTABLE",
          413, "PAYLOAD_TOO_LARGE",
          415, "UNSUPPORTED_MEDIA_TYPE",
          503, "SERVICE_UNAVAILABLE");

  private static String defaultCode(HttpStatusCode status) {
    return DEFAULT_CODES.getOrDefault(status.value(), "HTTP_" + status.value());
  }
}
