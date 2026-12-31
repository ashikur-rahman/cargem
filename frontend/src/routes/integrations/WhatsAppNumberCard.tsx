import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { whatsappApi } from "@/features/integrations/api";
import type { WhatsAppNumber } from "@/features/integrations/types";
import { P, useCan } from "@/lib/permissions";

const QUALITY: Record<string, string> = { GREEN: "Good", YELLOW: "Fair", RED: "Poor" };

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
        <div>
          <dt>Connected to Cargem</dt>
          <dd>{n.connected ? "Yes" : "Not yet"}</dd>
        </div>
        <div>
          <dt>Meta passes messages on to Cargem</dt>
          <dd>{n.delivering ? "Yes" : "Not yet"}</dd>
        </div>
        <div>
          <dt>What customers think of our messages</dt>
          <dd>{(n.quality && QUALITY[n.quality]) ?? "Not rated yet"}</dd>
        </div>
      </dl>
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
  const key = ["integrations", "whatsapp", "number"];
  const number = useQuery({ queryKey: key, queryFn: () => whatsappApi.number() });
  const connect = useMutation({
    mutationFn: () => whatsappApi.connect(pin),
    onSuccess: (now) => {
      queryClient.setQueryData(key, now);
      setPin("");
    },
  });
  const n = number.data;
  function submit(e: FormEvent) {
    e.preventDefault();
    if (!connect.isPending) connect.mutate();
  }
  return (
    <section className="card mailbox-card" aria-labelledby="whatsapp-number-title">
      <div className="mailbox-card-header">
        <h2 id="whatsapp-number-title">The number at Meta</h2>
        {n && !n.problem && (
          <span className={`badge ${n.connected && n.delivering ? "badge-success" : "badge-warning"}`}>
            {n.connected && n.delivering ? "Ready" : "Not connected"}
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
      {n && !n.problem && !(n.connected && n.delivering) && canManage && (
        <form className="whatsapp-connect" onSubmit={submit}>
          {!n.connected && (
            <>
              <p>
                Connecting gives {n.phone ?? "this number"} to Cargem. It must not be in WhatsApp on a
                phone any more.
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
          <button type="submit" className="button-primary" disabled={connect.isPending}>
            {connect.isPending ? "Connecting…" : "Connect to Cargem"}
          </button>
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
