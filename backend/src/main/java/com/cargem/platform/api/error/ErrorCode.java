package com.cargem.platform.api.error;

/**
 * Stable, machine-readable error codes. The string value is part of the API contract (see
 * docs/architecture/API_SPECIFICATION.md §1.2) and must never be reused with a different meaning.
 */
public enum ErrorCode {
  // Request / validation
  VALIDATION_FAILED(422, "One or more fields are invalid."),
  MALFORMED_REQUEST(400, "The request could not be parsed."),
  INVALID_RANGE(422, "The provided range is invalid."),
  INVALID_SORT_FIELD(422, "The requested sort field is not supported."),
  MAX_PAGE_SIZE_EXCEEDED(422, "The requested page size exceeds the maximum."),

  // Authentication
  UNAUTHENTICATED(401, "Authentication is required."),
  INVALID_CREDENTIALS(401, "Invalid email or password."),
  SESSION_EXPIRED(401, "Your session has expired. Please sign in again."),
  SESSION_REVOKED(401, "Your session is no longer valid. Please sign in again."),
  ACCOUNT_LOCKED(423, "This account is temporarily locked."),
  INVALID_TOKEN(400, "This link is invalid or has already been used."),
  TOKEN_EXPIRED(400, "This link has expired."),
  INVALID_CURRENT_PASSWORD(403, "The current password is incorrect."),
  PASSWORD_REUSED(422, "You cannot reuse one of your recent passwords."),
  WEAK_PASSWORD(422, "The password does not meet the requirements."),

  // Authorization
  FORBIDDEN(403, "You do not have permission to perform this action."),
  ACCESS_DENIED(403, "This action was denied."),
  PRIVILEGE_ESCALATION(403, "You cannot grant permissions you do not hold yourself."),
  SELF_ROLE_CHANGE_FORBIDDEN(403, "You cannot change your own roles."),
  SYSTEM_ROLE_IMMUTABLE(403, "This role cannot be modified."),
  LAST_ADMIN_PROTECTED(409, "The last active administrator cannot be removed."),
  USER_REQUIRES_ROLE(409, "A user must hold at least one role."),
  UNKNOWN_PERMISSION(422, "The permission code is not recognised."),
  UNKNOWN_ROLE(422, "The role is not recognised."),
  ROLE_IN_USE(409, "This role is still assigned to users."),

  // Not found
  NOT_FOUND(404, "The requested resource was not found."),
  METHOD_NOT_ALLOWED(405, "That method is not supported for this resource."),
  VEHICLE_NOT_FOUND(404, "The vehicle was not found."),
  FILE_NOT_FOUND(404, "The file was not found."),

  // Concurrency
  VERSION_CONFLICT(412, "This record was changed by someone else. Reload and try again."),

  // Uniqueness and state conflicts
  DUPLICATE_VIN(409, "This VIN is already recorded."),
  DUPLICATE_REGISTRATION(409, "This registration is already recorded."),
  DUPLICATE_INVOICE(409, "This invoice number already exists for this supplier."),
  EMAIL_ALREADY_EXISTS(409, "This email address is already in use."),
  USERNAME_ALREADY_EXISTS(409, "This username is already in use."),
  EMAIL_REQUIRED(422, "This account has no email address, so a link cannot be sent to it."),
  INVALID_TOTP(401, "That authenticator code is not valid."),
  TOTP_ALREADY_ENROLLED(409, "A second factor is already enrolled for this account."),
  VEHICLE_ALREADY_SOLD(409, "This vehicle already has a sale."),
  VEHICLE_ALREADY_RESERVED(409, "This vehicle is already reserved."),
  VEHICLE_ALREADY_PURCHASED(409, "This vehicle already has a purchase line."),
  VEHICLE_RESERVED_FOR_OTHER_CUSTOMER(409, "This vehicle is reserved for a different customer."),
  VEHICLE_NOT_RESERVABLE(422, "This vehicle cannot be reserved in its current status."),
  VEHICLE_NOT_EDITABLE(409, "This vehicle cannot be edited in its current status."),
  VEHICLE_NOT_PRICED(409, "This vehicle cannot be repriced in its current status."),
  VEHICLE_ARCHIVED(409, "This vehicle is archived."),
  CANCELLATION_NOT_PERMITTED(409, "This record cannot be cancelled."),
  ARCHIVE_NOT_PERMITTED(409, "This vehicle cannot be archived."),
  DELETE_NOT_PERMITTED(409, "This record cannot be deleted."),
  UNARCHIVE_TARGET_INVALID(422, "The previous status cannot be restored."),

  // Lifecycle
  INVALID_TRANSITION(422, "That status change is not allowed."),
  TRANSITION_FORBIDDEN(403, "You cannot perform that status change."),
  PUBLICATION_REQUIREMENTS_UNMET(422, "Some requirements must be met before publishing."),
  PREPARATION_INCOMPLETE(422, "Mandatory preparation tasks are outstanding."),
  INSPECTION_REQUIRED(422, "A completed inspection is required."),
  INSPECTION_FAILED(422, "The inspection did not pass."),
  INSPECTION_RESULT_INCONSISTENT(422, "The inspection result contradicts its checklist."),
  ADVISORIES_UNACKNOWLEDGED(422, "Advisories must be acknowledged."),
  MISSING_PURCHASE(422, "A purchase line is required."),
  PURCHASE_NOT_APPROVED(422, "The purchase must be approved first."),
  SELF_APPROVAL_FORBIDDEN(403, "You cannot approve your own purchase."),
  APPROVAL_REQUIRED(422, "This needs approval."),
  SELLING_BELOW_MINIMUM(422, "The price is below the minimum selling price."),
  STOCK_LOCATION_REQUIRED(422, "A stock location is required."),
  NO_PREPARATION_TASKS(422, "Add at least one preparation task."),
  REASON_REQUIRED(422, "A reason is required."),
  INVALID_DATE(422, "The date is not valid for this action."),
  INVALID_DELIVERY_DATE(422, "The delivery date cannot precede the sale."),
  IDD_NOT_ACKNOWLEDGED(
      422,
      "The customer must acknowledge or sign the Initial Document Disclosure before a finance"
          + " application can start."),

  // Files
  UNSUPPORTED_FILE_TYPE(400, "That file type is not accepted."),
  FILE_TOO_LARGE(413, "The file exceeds the maximum size."),
  IMAGE_LIMIT_EXCEEDED(422, "This vehicle already has the maximum number of images."),
  DOCUMENT_LIMIT_EXCEEDED(422, "This vehicle already has the maximum number of documents."),

  // Throttling
  RATE_LIMITED(429, "Too many requests. Try again shortly."),
  EXPORT_CONCURRENCY_LIMIT(429, "Another export is already running."),

  // Third-party intake (ADR-092)
  IDEMPOTENCY_KEY_REUSED(409, "This idempotency key was already used with a different request."),
  DUPLICATE_CUSTOMER(409, "A customer with this email or mobile number already exists."),

  // Internal chat (ADR-125)
  CHAT_NOT_A_MEMBER(403, "You are no longer a member of this conversation."),
  CHAT_PERSON_UNAVAILABLE(422, "This colleague cannot use chat."),
  CHAT_LAST_MANAGER(422, "A group needs at least one manager."),

  // Server
  ADDRESS_LOOKUP_UNAVAILABLE(503, "Address lookup is not available. Type the address instead."),
  WHATSAPP_UNAVAILABLE(503, "WhatsApp could not be reached. Try again in a minute."),
  INTERNAL_ERROR(500, "Something went wrong. Please quote the request id.");

  private final int status;
  private final String defaultDetail;

  ErrorCode(int status, String defaultDetail) {
    this.status = status;
    this.defaultDetail = defaultDetail;
  }

  public int status() {
    return status;
  }

  public String defaultDetail() {
    return defaultDetail;
  }

  public String code() {
    return name();
  }
}
