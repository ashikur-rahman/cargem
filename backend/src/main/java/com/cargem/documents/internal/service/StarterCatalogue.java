package com.cargem.documents.internal.service;

import com.cargem.documents.api.TemplateDtos.Field;
import com.cargem.documents.api.TemplateDtos.FieldType;
import java.util.List;

/**
 * The initial template catalogue from the client brief of 2026-12-16 (M-CUSTOMER-DOCUMENTS §4.5).
 * Seeded once per dealership as version 1; from then on the wording is the dealership's to edit in
 * Settings. The IDD wording is a DRAFT the client must replace (OD-CDOC-2).
 */
final class StarterCatalogue {

  private StarterCatalogue() {}

  record Starter(
      String code,
      String name,
      String description,
      String category,
      String kind,
      String trigger,
      String unavailableReason,
      String deliveryCode,
      String subject,
      String body,
      List<Field> fields,
      boolean acknowledgement,
      boolean signature,
      String consent,
      Integer linkDays) {}

  private static Field staff(String key, String label, FieldType type, boolean required) {
    return new Field(key, label, type, required, null, null, null, null);
  }

  static final String DOCUMENT_LINK = "DOCUMENT_LINK";

  static final String DOCUMENT_REQUEST = "DOCUMENT_REQUEST";

  static final List<Starter> ALL =
      List.of(
          new Starter(
              DOCUMENT_LINK,
              "Document link email",
              "The email that carries the secure link to a customer document. Never attaches the document.",
              "NOTIFICATION",
              "MESSAGE",
              "DOCUMENT_ISSUED",
              null,
              null,
              "Your documents from {{dealership.name}}",
              """
              Dear {{customer.firstName}},

              {{salesperson.name}} at {{dealership.name}} has shared a document with you.

              Please open it using this secure link:
              {{document.link}}

              The link is personal to you and will expire. If you did not expect this email, please contact us on {{dealership.phone}}.

              Kind regards,
              {{salesperson.name}}
              {{dealership.name}}""",
              List.of(),
              false,
              false,
              null,
              null),
          new Starter(
              "IDD",
              "Initial Document Disclosure",
              "Our services and the customer's permission to carry out a credit check. Not an approval of finance.",
              "DISCLOSURE",
              "DOCUMENT",
              "FINANCE_REQUESTED",
              null,
              DOCUMENT_LINK,
              "Initial Document Disclosure",
              """
              # Initial Document Disclosure

              **DRAFT: replace this wording with the dealership's approved disclosure before use.**

              Dear {{customer.firstName}},

              Thank you for your interest in arranging finance through {{dealership.name}}. Before we look at finance options with you, we must tell you about our service and ask your permission to carry out a credit check.

              # About our service
              - {{dealership.name}} acts as a credit broker, not a lender.
              - We work with a panel of lenders and may receive a commission from the lender we introduce you to.
              - We will explain the options available to you before you decide.

              # Credit check
              To find finance that suits you, we and the lenders we introduce you to will search your credit file. A search may be recorded on your credit file.

              # What this document is not
              Acknowledging this document is **not** an application for finance and **not** an approval of finance. Any offer of finance is made by a lender and is subject to status.

              If you have any questions, please contact {{salesperson.name}} on {{dealership.phone}}.""",
              List.of(),
              true,
              false,
              "I have read this Initial Document Disclosure and I authorise {{dealership.name}} to carry out a credit check. I understand that this is not an approval of finance.",
              14),
          new Starter(
              "RESERVATION_CONFIRMATION",
              "Vehicle Reservation Confirmation",
              "Confirms the vehicle is reserved for the customer and until when.",
              "RECEIPT",
              "DOCUMENT",
              "VEHICLE_RESERVED",
              null,
              DOCUMENT_LINK,
              "Vehicle reservation confirmation",
              """
              # Vehicle Reservation Confirmation

              Dear {{customer.firstName}},

              Thank you for reserving a vehicle with {{dealership.name}}.

              - Vehicle: {{vehicle.description}}
              - Registration: {{vehicle.registration}}
              - Reservation fee paid: {{reservationFee}}
              - Reserved until: {{reservedUntil}}

              Please contact {{salesperson.name}} if any of these details are not correct.""",
              List.of(
                  staff("reservationFee", "Reservation fee (£)", FieldType.MONEY, true),
                  staff("reservedUntil", "Reserved until", FieldType.DATE, true)),
              false,
              true,
              "I confirm the details above are correct and I agree to sign this document electronically.",
              14),
          new Starter(
              "DEPOSIT_RECEIPT",
              "Deposit Receipt",
              "A receipt for a deposit the customer has paid.",
              "RECEIPT",
              "DOCUMENT",
              "DEPOSIT_RECEIVED",
              null,
              DOCUMENT_LINK,
              "Deposit receipt",
              """
              # Deposit Receipt

              Dear {{customer.firstName}},

              We confirm we have received your deposit.

              - Vehicle: {{vehicle.description}}
              - Registration: {{vehicle.registration}}
              - Deposit received: {{depositAmount}}
              - Paid by: {{paymentMethod}}
              - Date received: {{paymentDate}}

              Reference: {{document.reference}}""",
              List.of(
                  staff("depositAmount", "Deposit amount (£)", FieldType.MONEY, true),
                  new Field(
                      "paymentMethod",
                      "Payment method",
                      FieldType.CHOICE,
                      true,
                      null,
                      List.of("Card", "Bank transfer", "Cash"),
                      null,
                      null),
                  staff("paymentDate", "Date received", FieldType.DATE, true)),
              false,
              true,
              "I confirm I paid the deposit above and I agree to sign this receipt electronically.",
              14),
          new Starter(
              "FINANCE_UPDATE",
              "Finance Application Update",
              "Tells the customer how their finance application is progressing.",
              "FINANCE",
              "MESSAGE",
              "FINANCE_STATUS_CHANGED",
              null,
              null,
              "An update on your finance application",
              """
              Dear {{customer.firstName}},

              Here is an update on your vehicle finance application:

              {{statusUpdate}}

              Please contact {{salesperson.name}} on {{dealership.phone}} if you have any questions.

              Kind regards,
              {{salesperson.name}}
              {{dealership.name}}""",
              List.of(staff("statusUpdate", "Update for the customer", FieldType.MULTILINE, true)),
              false,
              false,
              null,
              null),
          new Starter(
              "FINANCE_APPROVED",
              "Finance Approved",
              "Tells the customer their finance was approved, with the figures the salesperson enters.",
              "FINANCE",
              "MESSAGE",
              "FINANCE_APPROVED",
              null,
              null,
              "Your vehicle finance has been approved",
              """
              Dear {{customer.firstName}},

              We are pleased to inform you that your vehicle finance has been approved.

              Your proposed finance details are:
              - Monthly payment: {{monthlyPayment}}
              - Finance term: {{financeTerm}} months
              - APR: {{apr}}

              Please contact our sales team for further information.

              Kind regards,
              {{salesperson.name}}
              {{dealership.name}}""",
              List.of(
                  staff("monthlyPayment", "Monthly payment (£)", FieldType.MONEY, true),
                  new Field(
                      "financeTerm",
                      "Finance term (months)",
                      FieldType.INTEGER,
                      true,
                      null,
                      null,
                      1L,
                      120L),
                  staff("apr", "APR (%)", FieldType.PERCENT, true)),
              false,
              false,
              null,
              null),
          new Starter(
              "FINANCE_DECLINED",
              "Finance Declined",
              "Tells the customer the lender declined the application.",
              "FINANCE",
              "MESSAGE",
              "FINANCE_DECLINED",
              null,
              null,
              "Your vehicle finance application",
              """
              Dear {{customer.firstName}},

              Thank you for applying for vehicle finance through {{dealership.name}}. Unfortunately the lender has not been able to approve your application on this occasion.

              {{nextSteps}}

              {{salesperson.name}} will be happy to talk through other options with you on {{dealership.phone}}.

              Kind regards,
              {{salesperson.name}}
              {{dealership.name}}""",
              List.of(staff("nextSteps", "Next steps (optional)", FieldType.MULTILINE, false)),
              false,
              false,
              null,
              null),
          new Starter(
              "FINAL_INVOICE",
              "Final Invoice",
              "The customer's final invoice.",
              "INVOICE",
              "DOCUMENT",
              "INVOICE_GENERATED",
              "Invoices can be issued once the invoicing decision (OD-002) is made.",
              DOCUMENT_LINK,
              "Your invoice",
              """
              # Invoice

              Dear {{customer.firstName}},

              - Vehicle: {{vehicle.description}}
              - Registration: {{vehicle.registration}}
              - Total: {{invoiceTotal}}

              Reference: {{document.reference}}""",
              List.of(staff("invoiceTotal", "Invoice total (£)", FieldType.MONEY, true)),
              false,
              true,
              "I confirm I have received this invoice and I agree to sign it electronically.",
              30),
          new Starter(
              "COLLECTION_CONFIRMATION",
              "Vehicle Collection Confirmation",
              "Confirms when and where the customer collects the vehicle.",
              "AGREEMENT",
              "DOCUMENT",
              "COLLECTION_ARRANGED",
              null,
              DOCUMENT_LINK,
              "Your vehicle collection",
              """
              # Vehicle Collection Confirmation

              Dear {{customer.firstName}},

              Your vehicle is ready to collect.

              - Vehicle: {{vehicle.description}}
              - Registration: {{vehicle.registration}}
              - Collection date: {{collectionDate}}
              - Collection time: {{collectionTime}}
              - Location: {{site.name}}

              Please bring your driving licence. Contact {{salesperson.name}} on {{dealership.phone}} if you need to change the time.""",
              List.of(
                  staff("collectionDate", "Collection date", FieldType.DATE, true),
                  staff("collectionTime", "Collection time", FieldType.TEXT, true)),
              false,
              true,
              "I confirm the collection arrangements above and I agree to sign this document electronically.",
              14),
          new Starter(
              "DOCUMENT_REQUEST",
              "Document Request",
              "Asks the customer to upload documents such as a driving licence or proof of address.",
              "REQUEST",
              "MESSAGE",
              "DOCUMENTS_REQUIRED",
              null,
              null,
              "Documents needed for your vehicle purchase",
              """
              Dear {{customer.firstName}},

              To continue with your vehicle purchase, please send us the following:

              {{requestedDocuments}}

              You can upload them securely here:
              {{document.link}}

              Kind regards,
              {{salesperson.name}}
              {{dealership.name}}""",
              List.of(staff("requestedDocuments", "Documents needed", FieldType.MULTILINE, true)),
              false,
              false,
              null,
              null),
          new Starter(
              "FOLLOW_UP",
              "General Customer Follow-up",
              "A follow-up message the salesperson writes.",
              "NOTIFICATION",
              "MESSAGE",
              "MANUAL",
              null,
              null,
              "Following up from {{dealership.name}}",
              """
              Dear {{customer.firstName}},

              {{message}}

              Kind regards,
              {{salesperson.name}}
              {{dealership.name}}""",
              List.of(staff("message", "Message", FieldType.MULTILINE, true)),
              false,
              false,
              null,
              null));
}
