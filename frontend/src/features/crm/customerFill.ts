import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { api } from "@/lib/api-client";
import type { MatchedCustomer } from "./types";

/** What the record filled in, with what was there before, per field. */
export type Filled<K extends string> = Partial<
  Record<K, { before: string; value: string }>
>;

/** The form without what a record filled in; a field changed since by hand is left as it is. */
export function undoFill<K extends string>(
  form: Record<K, string>,
  filled: Filled<K>,
): Record<K, string> {
  const next = { ...form };
  for (const key of Object.keys(filled) as K[]) {
    const f = filled[key];
    if (f && next[key] === f.value) next[key] = f.before;
  }
  return next;
}

/**
 * The form filled from a customer's record. What the record holds replaces what was typed, except
 * the phone and email: those are what was looked up, so they are only filled when empty.
 */
export function fillForm<K extends string>(
  form: Record<K, string>,
  values: Partial<Record<K, string | undefined>>,
  contactKeys: readonly K[],
): { form: Record<K, string>; filled: Filled<K> } {
  const next = { ...form };
  const filled: Filled<K> = {};
  for (const key of Object.keys(values) as K[]) {
    const value = values[key];
    if (!value || next[key] === value) continue;
    if (contactKeys.includes(key) && next[key].trim()) continue;
    filled[key] = { before: next[key], value };
    next[key] = value;
  }
  return { form: next, filled };
}

const EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]{2,}$/;

/** A finished email or number; the server ignores anything shorter as well. */
function complete(value: string, kind: "email" | "phone"): string {
  const v = value.trim();
  if (kind === "email") return EMAIL.test(v) ? v : "";
  return v.replace(/\D/g, "").length >= 10 ? v : "";
}

const NOTHING = JSON.stringify({ email: "", mobile: "", telephone: "" });

/**
 * EP-CUST-010 (client 28 Dec, ADR-142): when the email or phone typed belongs to a customer who is
 * already here, the form fills with their details, so nobody makes the same customer twice. Typing
 * a different number takes the details out again, so they never end up on someone else.
 *
 * `match` is that customer; `several` is true when the details belong to more than one. Both say
 * something only about the number and email as they stand now: from the moment one is changed until
 * the look-up has answered (`checking`) nobody is known, and the form must not be saved. A look-up
 * that fails counts as nobody found; the server refuses a second customer with the same details.
 */
export function useCustomerFill<K extends string>({
  form,
  setForm,
  keys,
  values,
}: {
  form: Record<K, string>;
  setForm: (form: Record<K, string>) => void;
  keys: { email: K; mobile: K; telephone?: K };
  values: (c: MatchedCustomer) => Partial<Record<K, string | undefined>>;
}): {
  match: MatchedCustomer | undefined;
  several: boolean;
  checking: boolean;
} {
  const [filled, setFilled] = useState<Filled<K>>({});
  const [match, setMatch] = useState<MatchedCustomer | undefined>();

  // Only what a person typed is looked up, never what the record itself filled in.
  const typed = (key: K | undefined, kind: "email" | "phone") =>
    key === undefined || filled[key]?.value === form[key]
      ? ""
      : complete(form[key], kind);
  const email = typed(keys.email, "email");
  const mobile = typed(keys.mobile, "phone");
  const telephone = typed(keys.telephone, "phone");
  const now = JSON.stringify({ email, mobile, telephone });
  const [asked, setAsked] = useState(now);
  useEffect(() => {
    const t = window.setTimeout(() => setAsked(now), 300);
    return () => window.clearTimeout(t);
  }, [now]);

  const nothing = asked === NOTHING;
  const found = useQuery({
    queryKey: ["crm", "customer-match", asked],
    queryFn: () =>
      api.post<MatchedCustomer[]>("/crm/customers/match", JSON.parse(asked)),
    enabled: !nothing,
  });
  const settled = asked === now && (nothing || !found.isPending);
  const people = nothing ? [] : (found.data ?? []);
  const next = people.length === 1 ? people[0] : undefined;

  useEffect(() => {
    if (!settled || next?.publicId === match?.publicId) return;
    const clean = undoFill(form, filled);
    const contactKeys = [keys.email, keys.mobile, keys.telephone].filter(
      (k): k is K => k !== undefined,
    );
    const done = next
      ? fillForm(clean, values(next), contactKeys)
      : { form: clean, filled: {} };
    setForm(done.form);
    setFilled(done.filled);
    setMatch(next);
    // Only a different answer changes the form; typing in it does not run this again.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [settled, next?.publicId]);

  const answered = settled && next?.publicId === match?.publicId;
  return {
    match: answered ? match : undefined,
    several: answered && people.length > 1,
    checking: !answered,
  };
}

export function matchName(c: MatchedCustomer): string {
  return (
    [c.firstName, c.lastName].filter(Boolean).join(" ") ||
    c.companyName ||
    c.email ||
    c.mobile ||
    "this customer"
  );
}
