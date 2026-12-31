import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useLocation, useParams, useSearchParams } from "react-router-dom";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import Tabs, { type TabItem, TabPanel } from "@/components/ui/Tabs";
import { activitiesApi } from "@/features/crm/activities";
import { crmApi } from "@/features/crm/api";
import ComposeDialog, { type ComposeChannel } from "@/features/crm/components/ComposeDialog";
import FollowUps from "@/features/crm/components/FollowUps";
import HistoryTimeline from "@/features/crm/components/HistoryTimeline";
import { LeadPhoneBar } from "@/features/crm/components/LeadPhone";
import LeadActionBar from "@/features/crm/components/lead/LeadActionBar";
import LeadCustomer from "@/features/crm/components/lead/LeadCustomer";
import LeadDeals from "@/features/crm/components/lead/LeadDeals";
import LeadEnquiries from "@/features/crm/components/lead/LeadEnquiries";
import LeadNextNav from "@/features/crm/components/lead/LeadNextNav";
import LeadNotes, { LeadNoteBox } from "@/features/crm/components/lead/LeadNotes";
import LeadTimeline from "@/features/crm/components/lead/LeadTimeline";
import LeadTopBar from "@/features/crm/components/lead/LeadTopBar";
import LeadWhatsApp from "@/features/crm/components/lead/LeadWhatsApp";
import LogCallDialog from "@/features/crm/components/lead/LogCallDialog";
import { financeStepsOf, historyOf } from "@/features/crm/history";
import { timelineOf } from "@/features/crm/leadTimeline";
import { neighboursIn, ownLeads, trailOf } from "@/features/crm/leadTrail";
import type { MessageItem } from "@/features/crm/types";
import { useBoardOnce } from "@/features/crm/useBoardOnce";
import { useWhatsAppUnread } from "@/features/whatsapp/useWhatsApp";
import { useLeadMessages } from "@/features/crm/useLeadMessages";
import { customerDocumentsApi } from "@/features/documents/customerDocuments";
import LeadDocumentsCard from "@/features/documents/LeadDocumentsCard";
import { ApiError } from "@/lib/api-client";
import { useCan, P } from "@/lib/permissions";
import { useMedia } from "@/lib/useMedia";
import { useNarrow } from "@/lib/useNarrow";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import NotFoundPage from "@/routes/errors/NotFoundPage";

/** Too small for two columns side by side; lead.css uses the same limits. */
const STACKED = "(max-width: 1099px), (max-height: 599px)";

type TabId =
  "details" | "timeline" | "whatsapp" | "documents" | "appointments" | "deals";

/** A lead starts afresh: a typed note or an open pop-up never carries over to the next lead. */
export default function LeadPage() {
  const { publicId = "" } = useParams();
  return <LeadWorkspace key={publicId} publicId={publicId} />;
}

/**
 * The lead screen (EP-LBC-002) as a workspace (ADR-158, the user's reference of 29 Dec): a bar with the
 * lead's stage, temperature, salesperson and quick actions; the customer, the cars, other enquiries and
 * notes on the left; and on the right the Timeline, WhatsApp, Documents, Appointments and Quotes & deals
 * as tabs, with logging a call and writing to the customer under them. On a tablet and a phone the
 * left side is a tab of its own, Details, and the page scrolls as a whole.
 */
function LeadWorkspace({ publicId }: { publicId: string }) {
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const location = useLocation();
  const canMove = useCan(P.crmMoveLead);
  const canSeeCustomer = useCan(P.customersView);
  const canFollowUp = useCan(P.crmManageActivity);
  const narrow = useNarrow();
  const stacked = useMedia(STACKED);
  const [note, setNote] = useState("");
  const [compose, setCompose] = useState<{
    channel: ComposeChannel;
    replySubject?: string | undefined;
  } | null>(null);
  const [calling, setCalling] = useState(false);
  const [showHistory, setShowHistory] = useState(false);

  const lead = useQuery({
    queryKey: ["crm", "lead", publicId],
    queryFn: () => crmApi.lead(publicId),
  });
  const options = useQuery({
    queryKey: ["crm", "options"],
    queryFn: () => crmApi.options(),
  });
  const customerId = lead.data?.customerPublicId;
  const customer = useQuery({
    queryKey: ["crm", "customer", customerId],
    queryFn: () => crmApi.customer(customerId!),
    enabled: !!customerId && canSeeCustomer,
  });
  // Changes to the customer's profile join the lead's history (EP-CUST-006).
  const changes = useQuery({
    queryKey: ["crm", "customer", customerId, "changes"],
    queryFn: () => crmApi.customerChanges(customerId!),
    enabled: !!customerId && canSeeCustomer,
  });
  const { query: messages, refresh: refreshMessages } = useLeadMessages(publicId);
  // The queries of the Appointments and Documents tabs, for the figures on the tabs.
  const bookings = useQuery({
    queryKey: ["crm", "activities", publicId],
    queryFn: () => activitiesApi.forLead(publicId),
    enabled: canFollowUp,
  });
  const documents = useQuery({
    queryKey: ["documents", "lead", publicId],
    queryFn: () => customerDocumentsApi.leadCard(publicId),
    refetchOnWindowFocus: "always",
  });
  // For finance that was withdrawn. There is none before the customer acknowledged or signed the IDD.
  const hadIdd = documents.data?.documents.some(
    (d) => d.templateCode === "IDD" && d.completedAt,
  );
  const ofCustomer = useQuery({
    queryKey: ["documents", "customer", customerId],
    queryFn: () => customerDocumentsApi.customer(customerId!),
    enabled: !!customerId && canSeeCustomer && !!hadIdd,
  });
  const whatsAppConnected = useWhatsAppUnread().data?.connected;
  const board = useBoardOnce(!!lead.data);

  if (lead.isLoading) return <TableSkeleton rows={6} columns={2} />;
  if (lead.error instanceof ApiError && lead.error.isForbidden)
    return <ForbiddenPage />;
  if (lead.error instanceof ApiError && lead.error.status === 404)
    return <NotFoundPage />;
  if (lead.isError || !lead.data) {
    return (
      <ErrorState
        message="Could not load this lead."
        onRetry={() => void lead.refetch()}
      />
    );
  }

  const l = lead.data;
  const isOpen = !l.wonAt && !l.lostAt;
  const canSend = canFollowUp && !l.doNotContact;
  const stageLabel = (code?: string) =>
    options.data?.stages.find((s) => s.code === code)?.label ?? code ?? "—";
  const lostLabel = (code?: string) =>
    options.data?.lostReasons.find((r) => r.code === code)?.label ?? code;
  // The primary registration first, then the lead's others, then the customer's other cars (ADR-134).
  const plates = [
    ...(l.vehicleRegistration ? [l.vehicleRegistration] : []),
    ...(l.registrations ?? []).map((r) => r.vrm),
    ...(customer.data?.vrms ?? []),
  ].filter(
    (v, i, all) =>
      all.findIndex((x) => x.replace(/\s/g, "") === v.replace(/\s/g, "")) === i,
  );
  // ADR-137: Schedule books on this lead, its customer and its primary car.
  const scheduleTarget = {
    leadPublicId: l.publicId,
    customerPublicId: l.customerPublicId ?? undefined,
    name: l.customerName ?? "This customer",
    vehicleRegistration: l.vehicleRegistration ?? undefined,
    registrations: plates,
  };

  const finance = financeStepsOf(
    l,
    documents.data?.finance,
    ofCustomer.data?.financeApplications,
  );
  const history = historyOf(l, stageLabel, changes.data ?? [], finance);
  const entries = timelineOf({
    lead: l,
    history,
    messages: messages.data ?? [],
    documents: documents.data,
    bookings: bookings.data ?? [],
    lostLabel,
  });
  const gaps = [
    { what: "the messages", query: messages },
    { what: "the documents and finance", query: documents },
    { what: "the calls and bookings", query: bookings },
  ]
    .filter((g) => g.query.isError)
    .map((g) => ({ what: g.what, retry: () => void g.query.refetch() }));
  const whatsApp = (messages.data ?? []).filter((m) => m.channel === "WHATSAPP");
  const booked = (bookings.data ?? []).filter((b) => b.status === "OPEN");
  const overdue = booked.filter((b) => b.overdue).length;

  const tabs: TabItem<TabId>[] = [
    ...(stacked ? [{ id: "details" as const, label: "Details" }] : []),
    { id: "timeline", label: "Timeline" },
    {
      id: "whatsapp",
      label: "WhatsApp",
      icon: <Icon name="message-circle" size={16} className="lw-whatsapp" />,
      count: whatsApp.length,
    },
    { id: "documents", label: "Documents", count: documents.data?.documents.length },
    ...(canFollowUp
      ? [
          {
            id: "appointments" as const,
            label: "Appointments",
            count: booked.length,
            alert: overdue > 0 ? `${overdue} overdue` : undefined,
          },
        ]
      : []),
    { id: "deals", label: "Quotes & deals" },
  ];
  const home: TabId = stacked ? "details" : "timeline";
  const tab = tabs.find((t) => t.id === params.get("tab"))?.id ?? home;
  function open(id: TabId) {
    // The customer reads, signs and uploads on a phone of their own, so a tab opens with what is there
    // now; what was read moments ago is good enough.
    for (const queryKey of [["crm", "lead", publicId, "messages"], ["documents"]])
      void queryClient.refetchQueries({ queryKey, type: "active", stale: true });
    const next = new URLSearchParams(params);
    if (id === home) next.delete("tab");
    else next.set("tab", id);
    setParams(next, { replace: true, state: location.state as unknown });
  }
  const onlyMessages = params.get("show") === "messages";
  function showOnly(only: boolean) {
    const next = new URLSearchParams(params);
    if (only) next.set("show", "messages");
    else next.delete("show");
    setParams(next, { replace: true, state: location.state as unknown });
  }

  const trail = trailOf(location.state, l.publicId);
  const own = ownLeads(board.data, l);
  const at = neighboursIn(trail?.ids ?? own.ids, l.publicId);
  const whose = l.assignedUserName ? `${l.assignedUserName}'s` : "Unassigned";
  const siteName = board.data?.columns
    .flatMap((c) => c.leads)
    .find((c) => c.publicId === l.publicId)?.siteName;

  const outcome = params.get("outcome");
  // Once WhatsApp is connected, a message is written in the chat itself (ADR-161).
  const write = (channel: ComposeChannel) =>
    channel === "WHATSAPP" && whatsAppConnected ? open("whatsapp") : setCompose({ channel });
  const reply = canSend
    ? (m: MessageItem) =>
        setCompose({ channel: "EMAIL", replySubject: m.subject ?? undefined })
    : undefined;

  const noteBox = <LeadNoteBox lead={l} draft={note} onDraft={setNote} />;
  const details = (
    <>
      <LeadCustomer
        lead={l}
        customer={customer.data}
        isOpen={isOpen}
        siteName={siteName}
      />
      <LeadEnquiries
        lead={l}
        plates={plates}
        isOpen={isOpen}
        finance={documents.data?.finance}
        onDeals={() => open("deals")}
        onFinance={() => open("documents")}
      />
      <LeadNotes lead={l}>{stacked && noteBox}</LeadNotes>
    </>
  );
  const actions = (
    <LeadActionBar lead={l} onCall={() => setCalling(true)} onCompose={write} />
  );
  const panel = { group: "lead" };

  return (
    <main className="page page-wide lw">
      <LeadTopBar
        lead={l}
        options={options.data}
        back={trail?.back ?? "/crm/leads"}
        next={
          at && (
            <LeadNextNav
              at={at}
              query={tab === home ? "" : `?tab=${tab}`}
              hint={
                trail
                  ? "The list you opened this lead from"
                  : own.inStage
                    ? `${whose} open leads in ${l.stageLabel}, longest in the stage first`
                    : `${whose} open leads, stage by stage`
              }
            />
          )
        }
        target={scheduleTarget}
        onEmail={() => write("EMAIL")}
      />
      {outcome === "ATTACHED" && (
        <div className="notice" role="status">
          This customer already has this open lead, so the enquiry was added to
          it instead of opening a second one. Its source and any new
          registration are listed here; the lead keeps its first source as
          primary.
        </div>
      )}
      {outcome === "CREATED" && (
        <div className="notice" role="status">
          New lead created.
        </div>
      )}

      <div className="lw-body">
        {!stacked && (
          <aside className="lw-side" aria-label="Customer and enquiry">
            {/* It scrolls by itself, so it takes keyboard focus to be scrolled without a mouse (WCAG 2.1.1). */}
            {/* eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex */}
            <div className="lw-scroll" tabIndex={0}>
              {details}
            </div>
            {noteBox}
          </aside>
        )}
        <div className="lw-main">
          <Tabs
            group="lead"
            label="Lead"
            tabs={tabs}
            active={tab}
            onChange={open}
          />
          {stacked && (tab === "timeline" || tab === "whatsapp") && actions}
          {stacked && (
            <TabPanel
              {...panel}
              id="details"
              active={tab === "details"}
              className="lw-details"
            >
              {details}
            </TabPanel>
          )}
          <TabPanel {...panel} id="timeline" active={tab === "timeline"}>
            <LeadTimeline
              entries={entries}
              messageCount={messages.data?.length ?? 0}
              historyCount={history.length}
              onlyMessages={onlyMessages}
              onOnlyMessages={showOnly}
              newestFirst={stacked}
              active={tab === "timeline"}
              loading={messages.isLoading}
              gaps={gaps}
              onHistory={() => setShowHistory(true)}
              onReply={reply}
            />
          </TabPanel>
          <TabPanel {...panel} id="whatsapp" active={tab === "whatsapp"}>
            <LeadWhatsApp
              lead={l}
              messages={whatsApp}
              onWrite={canSend ? () => write("WHATSAPP") : undefined}
              active={tab === "whatsapp"}
            />
          </TabPanel>
          <TabPanel {...panel} id="documents" active={tab === "documents"}>
            <LeadDocumentsCard
              leadPublicId={l.publicId}
              customerPhone={l.customerPhone}
            />
          </TabPanel>
          {canFollowUp && (
            <TabPanel {...panel} id="appointments" active={tab === "appointments"}>
              <FollowUps target={scheduleTarget} />
            </TabPanel>
          )}
          <TabPanel {...panel} id="deals" active={tab === "deals"}>
            <LeadDeals
              lead={l}
              outcome={
                l.wonAt
                  ? "Won"
                  : l.lostAt
                    ? `Lost: ${lostLabel(l.lostReasonCode) ?? ""}`
                    : l.stageLabel
              }
              finance={documents.data?.finance}
              onDocuments={() => open("documents")}
            />
          </TabPanel>
          {!stacked && actions}
        </div>
      </div>

      {narrow && canMove && isOpen && options.data && (
        <LeadPhoneBar lead={l} options={options.data} />
      )}
      <ComposeDialog
        lead={l}
        channel={compose?.channel ?? null}
        replySubject={compose?.replySubject}
        withWhatsApp
        onClose={() => setCompose(null)}
        onSent={() => {
          setCompose(null);
          refreshMessages();
        }}
      />
      {calling && <LogCallDialog lead={l} onClose={() => setCalling(false)} />}
      <Dialog
        open={showHistory}
        title="History"
        onClose={() => setShowHistory(false)}
      >
        <HistoryTimeline events={history} />
      </Dialog>
    </main>
  );
}
