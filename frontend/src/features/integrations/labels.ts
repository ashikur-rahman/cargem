/** Plain words for an email's outcome (EP-MAIL), shared by the list and the opened row. */
export const REASON_TEXT: Record<string, string> = {
  UNKNOWN_SENDER: "Sender is not a known lead source",
  FORWARDED: "A forwarded copy whose original sender is not a known lead source",
  EXISTING_CUSTOMER: "Duplicate: this phone or email is already a customer's",
  SEVERAL_CUSTOMERS:
    "Held: this phone or email belongs to more than one customer, so a person chooses",
  FORMAT_MISMATCH: "Known sender, but no name, phone or email found",
  NOTHING_TO_IDENTIFY: "No name, phone, email or registration found",
  UNREADABLE: "Not a readable email",
  TOO_LARGE: "Too large to store (over 15 MB); it is still in the mailbox",
  COULD_NOT_PROCESS:
    "Cargem could not take this in after three tries; it is still in the mailbox",
};

export const OUTCOME_TEXT: Record<string, string> = {
  CREATED: "New lead",
  ATTACHED: "Added to an open lead",
};
