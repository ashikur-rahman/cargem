import { useQuery } from "@tanstack/react-query";
import { whatsappApi } from "@/features/integrations/api";
import type { WhatsAppStatus } from "@/features/integrations/types";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import CopyButton from "@/components/ui/CopyButton";
import { formatDate } from "@/lib/format";
import WhatsAppNumberCard from "./WhatsAppNumberCard";

/** Where the connection stands, in one badge and one sentence. */
function standing(s: WhatsAppStatus): { label: string; badge: string; text: string } {
  if (!s.available) {
    return {
      label: "Not set up",
      badge: "badge-muted",
      text: "WhatsApp is not set up for this dealership.",
    };
  }
  if (!s.configured) {
    return {
      label: "Not connected",
      badge: "badge-warning",
      text: `The server is missing ${s.missingSettings.join(", ")}.`,
    };
  }
  if (!s.verifiedAt) {
    return {
      label: "Waiting for Meta",
      badge: "badge-warning",
      text: "The server is ready. In Meta, enter the callback address below with the same verify token, then press Verify and save.",
    };
  }
  if (!s.receiving) {
    return {
      label: "Receiving is off",
      badge: "badge-warning",
      text: "Meta knows the address. Until WHATSAPP_ENABLED is true on the server, Meta keeps new messages and tries again for up to 7 days.",
    };
  }
  return {
    label: s.sending ? "Connected" : "Receiving",
    badge: "badge-success",
    text: s.sending
      ? "Customers' messages go on their leads, and staff can answer them there."
      : `Customers' messages go on their leads. Staff can't answer yet: ${
          s.missingForSending.length > 0
            ? `the server is missing ${s.missingForSending.join(", ")}.`
            : "WHATSAPP_SEND_ENABLED is not true on the server."
        }`,
  };
}

/** The card itself, apart from its loading (EP-WA-001, ADR-160). */
export function WhatsAppCard({ status: s, origin }: { status: WhatsAppStatus; origin: string }) {
  const now = standing(s);
  const callback = s.callbackPath ? `${origin}${s.callbackPath}` : null;
  return (
    <section className="card mailbox-card" aria-labelledby="whatsapp-title">
      <div className="mailbox-card-header">
        <h2 id="whatsapp-title">Connection</h2>
        <span className={`badge ${now.badge}`}>{now.label}</span>
      </div>
      <p className="text-muted">{now.text}</p>
      {s.available && (
        <dl className="mailbox-facts">
          <div className="whatsapp-callback">
            <dt>Callback address for Meta</dt>
            <dd>
              {callback?.startsWith("https://") ? (
                <>
                  <code>{callback}</code>{" "}
                  <CopyButton text={callback} what="callback address" />
                </>
              ) : (
                "Open this page at Cargem's https address to see it. Meta can't reach this one."
              )}
            </dd>
          </div>
          <div>
            <dt>Phone number ID</dt>
            <dd>{s.phoneNumberId ?? "Not set"}</dd>
          </div>
          <div>
            <dt>Meta last checked the address</dt>
            <dd>{s.verifiedAt ? formatDate(s.verifiedAt) : "Not yet"}</dd>
          </div>
          <div>
            <dt>Last received</dt>
            <dd>{s.lastReceivedAt ? formatDate(s.lastReceivedAt) : "Nothing yet"}</dd>
          </div>
          <div>
            <dt>Received in all</dt>
            <dd>{s.received}</dd>
          </div>
          <div>
            <dt>Refused since the server started</dt>
            <dd>
              {s.refused}
              {s.lastRefusedAt ? `, last ${formatDate(s.lastRefusedAt)}` : ""}
            </dd>
          </div>
        </dl>
      )}
      {s.sending && s.testPhonesOnly && (
        <p className="notice" role="note">
          This server writes only to the test phones in WHATSAPP_ALLOWED_RECIPIENTS.
        </p>
      )}
      {s.accessRefusedAt && (
        <p className="form-error" role="alert">
          Meta has refused the access token since {formatDate(s.accessRefusedAt)}. Nothing can be sent
          until WHATSAPP_ACCESS_TOKEN on the server is replaced.
        </p>
      )}
      {s.filesWaiting > 0 && (
        <p className="notice" role="note">
          {s.filesWaiting === 1 ? "1 customer's file is" : `${s.filesWaiting} customers' files are`}{" "}
          still to be fetched from Meta, which keeps them for 7 days.
          {s.missingForSending.includes("WHATSAPP_ACCESS_TOKEN") &&
            " This needs WHATSAPP_ACCESS_TOKEN on the server."}
        </p>
      )}
      {s.failed > 0 && (
        <p className="form-error" role="alert">
          {s.failed} received but not handled after repeated tries. They are kept on the server.
        </p>
      )}
      {s.unhandled > 20 && (
        <p className="form-error" role="alert">
          {s.unhandled} received and still waiting to be handled.
        </p>
      )}
      {s.unknownNumber > 0 && (
        <p className="form-error" role="alert">
          {s.unknownNumber} received for another WhatsApp number. If that is not Meta's own test,
          check WHATSAPP_PHONE_NUMBER_ID on the server.
        </p>
      )}
      {s.refused > 0 && s.received === 0 && (
        <p className="form-error" role="alert">
          Everything so far was refused because the signature did not match. Check
          WHATSAPP_APP_SECRET on the server.
        </p>
      )}
    </section>
  );
}

/** The WhatsApp connection for administrators (ADR-160). */
export default function WhatsAppPage() {
  const status = useQuery({
    queryKey: ["integrations", "whatsapp", "status"],
    queryFn: () => whatsappApi.status(),
    refetchInterval: 15_000,
  });
  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>WhatsApp</h1>
          <p className="page-subtitle">
            Cargem's own connection to Meta's WhatsApp Cloud API. Secrets are kept on the server and
            never shown here.
          </p>
        </div>
      </header>
      {status.isLoading && <TableSkeleton rows={3} columns={3} />}
      {status.isError && (
        <ErrorState
          message="Could not load the WhatsApp connection."
          onRetry={() => void status.refetch()}
        />
      )}
      {status.data && <WhatsAppCard status={status.data} origin={window.location.origin} />}
      {status.data?.available && status.data.missingForSending.length === 0 && <WhatsAppNumberCard />}
    </main>
  );
}
