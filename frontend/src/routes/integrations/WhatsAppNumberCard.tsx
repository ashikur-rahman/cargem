import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { whatsappApi } from "@/features/integrations/api";
import type { WhatsAppNumber } from "@/features/integrations/types";
import { P, useCan } from "@/lib/permissions";

const QUALITY: Record<string, string> = { GREEN: "Good", YELLOW: "Fair", RED: "Poor" };

const NEW_NAME: Record<string, string> = {
  PENDING_REVIEW: "Meta is checking it",
  APPROVED: "approved, connect the number again to use it",
  DECLINED: "Meta has refused it",
};

/** What Meta says about the number, in words, and what is still missing there. */
export function NumberFacts({ number: n }: { number: WhatsAppNumber }) {
  if (n.problem) {
    return (
      <p className="form-error" role="alert">
        {n.problem}
      </p>
    );
  }
  return (
    <>
      <dl className="mailbox-facts">
        <div>
          <dt>Number</dt>
          <dd>{n.phone ?? "Not given"}</dd>
        </div>
        <div>
          <dt>Name customers see</dt>
          <dd>{n.name ?? "None yet"}</dd>
        </div>
        {n.newName && n.newName !== n.name && (
          <div>
            <dt>New name</dt>
            <dd>{[n.newName, NEW_NAME[n.newNameStatus ?? ""]].filter(Boolean).join(": ")}</dd>
          </div>
        )}
        <div>
          <dt>Connected to Cargem</dt>
          <dd>{n.connected ? "Yes" : "Not yet"}</dd>
        </div>
        <div>
          <dt>Meta passes messages on to Cargem</dt>
          <dd>{n.delivering ? "Yes" : "Not yet"}</dd>
        </div>
        {n.onPhone && (
          <div>
            <dt>Also on a phone</dt>
            <dd>Yes, in WhatsApp Business</dd>
          </div>
        )}
        <div>
          <dt>What customers think of our messages</dt>
          <dd>{(n.quality && QUALITY[n.quality]) ?? "Not rated yet"}</dd>
        </div>
      </dl>
      {n.onPhone && (
        <div className="notice" role="note">
          <p>
            This number is also in WhatsApp Business on a phone, and customers see one number for both.
            {n.phoneMessages !== false && " What staff write there shows in Cargem as “From the phone”."}
          </p>
          <ul>
            {n.phoneMessages === false && (
              <li>
                Meta does not pass on yet what staff write there. On Meta’s page open the app, Use
                cases, Customize, Configuration, and press Subscribe beside smb_message_echoes.
              </li>
            )}
            {!n.connected && (
              <li>
                The number is cut off from Cargem. Link it again on Meta’s page: the app, Use cases,
                Customize, Step 2. Production setup.
              </li>
            )}
            <li>
              The name and picture customers see are changed on that phone, under Tools, Profile.
            </li>
            <li>
              Open WhatsApp Business on it at least every 13 days. When it is not used for about two
              weeks, Meta cuts the number off from Cargem.
            </li>
          </ul>
        </div>
      )}
      {n.remarks.length > 0 && (
        <div className="notice" role="note">
          <p>Meta says:</p>
          <ul>
            {n.remarks.map((r) => (
              <li key={r}>{r}</li>
            ))}
          </ul>
        </div>
      )}
    </>
  );
}

/** Cargem's number at Meta, and doing what it still needs (EP-WA-013 and 014, ADR-161). */
export default function WhatsAppNumberCard() {
  const queryClient = useQueryClient();
  const canManage = useCan(P.integrationsManage);
  const [pin, setPin] = useState("");
  const [again, setAgain] = useState(false);
  const key = ["integrations", "whatsapp", "number"];
  const number = useQuery({ queryKey: key, queryFn: () => whatsappApi.number() });
  const connect = useMutation({
    mutationFn: () => whatsappApi.connect(pin, again),
    onSuccess: (now) => {
      queryClient.setQueryData(key, now);
      setPin("");
      setAgain(false);
    },
  });
  const n = number.data;
  const ready = !!n?.connected && n.delivering;
  function submit(e: FormEvent) {
    e.preventDefault();
    if (!connect.isPending) connect.mutate();
  }
  return (
    <section className="card mailbox-card" aria-labelledby="whatsapp-number-title">
      <div className="mailbox-card-header">
        <h2 id="whatsapp-number-title">The number at Meta</h2>
        {n && !n.problem && (
          <span className={`badge ${ready ? "badge-success" : "badge-warning"}`}>
            {ready ? "Ready" : "Not connected"}
          </span>
        )}
        <button
          type="button"
          className="button-secondary mailbox-check"
          disabled={number.isFetching}
          onClick={() => void number.refetch()}
        >
          {number.isFetching ? "Asking Meta…" : "Check again"}
        </button>
      </div>
      {number.isError && (
        <p className="form-error" role="alert">
          {number.error.message}
        </p>
      )}
      {n && <NumberFacts number={n} />}
      {ready && !again && canManage && !n.onPhone && (
        <p className="whatsapp-connect">
          Has Meta approved a new name for the number? Customers see it once you{" "}
          <button type="button" className="link-button" onClick={() => setAgain(true)}>
            connect the number again
          </button>
          , within 14 days of Meta's yes.
        </p>
      )}
      {n && !n.problem && (!ready || again) && canManage && (n.connected || !n.onPhone) && (
        <form className="whatsapp-connect" onSubmit={submit}>
          {(!n.connected || again) && (
            <>
              <p>
                {n.connected
                  ? "Do this after Meta's yes; before it, nothing changes. The PIN you type here replaces the number's old one."
                  : `Connecting gives ${n.phone ?? "this number"} to Cargem. It must not be in WhatsApp on a phone any more.`}
              </p>
              <div className="field">
                <label htmlFor="wa-pin">PIN of six digits</label>
                <input
                  id="wa-pin"
                  inputMode="numeric"
                  autoComplete="off"
                  pattern="\d{6}"
                  maxLength={6}
                  required
                  aria-describedby="wa-pin-hint"
                  value={pin}
                  onChange={(e) => setPin(e.target.value)}
                />
                <p id="wa-pin-hint" className="field-hint">
                  Choose it now and write it down. Meta asks for it when the number is connected
                  again. Cargem does not keep it.
                </p>
              </div>
            </>
          )}
          <div className="button-row">
            <button type="submit" className="button-primary" disabled={connect.isPending}>
              {connect.isPending ? "Connecting…" : again ? "Connect again" : "Connect to Cargem"}
            </button>
            {again && (
              <button
                type="button"
                className="button-secondary"
                disabled={connect.isPending}
                onClick={() => setAgain(false)}
              >
                Cancel
              </button>
            )}
          </div>
        </form>
      )}
      {connect.isError && (
        <p className="form-error" role="alert">
          {connect.error.message}
        </p>
      )}
    </section>
  );
}
