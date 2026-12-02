package com.cargem.platform.api.error;

/**
 * A business or domain failure with a stable code. Thrown by services; translated to an RFC 9457
 * response by the global handler. Never carries a stack trace or internal detail to the client.
 */
public class DomainException extends RuntimeException {

  private final ErrorCode errorCode;

  public DomainException(ErrorCode errorCode) {
    super(errorCode.defaultDetail());
    this.errorCode = errorCode;
  }

  public DomainException(ErrorCode errorCode, String detail) {
    super(detail);
    this.errorCode = errorCode;
  }

  public ErrorCode errorCode() {
    return errorCode;
  }
}
