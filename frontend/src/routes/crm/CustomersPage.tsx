import { useQuery } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import { RegPlate, SourceTag } from "@/features/crm/components/LeadTags";
import Pager from "@/components/ui/Pager";
import {
  EmptyState,
  ErrorState,
  TableSkeleton,
} from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";

const PAGE_SIZE = 25;

/**
 * The Customers list (EP-CUST-008, ADR-128): every customer of the dealership with contact
 * details, registrations of interest, lead sources and lead counts. Filter by lead source, search
 * by name, email, phone, postcode or registration, sort; all of it lives in the URL (AGENTS §7).
 * A row opens the customer page, which shows the leads, who has them and the documents.
 */
export default function CustomersPage() {
  const [params, setParams] = useSearchParams();
  const source = params.get("source") ?? "";
  const q = params.get("q") ?? "";
  const sort = params.get("sort") ?? "recent";
  const page = Number(params.get("page") ?? "0") || 0;
  const [text, setText] = useState(q);

  const query = new URLSearchParams();
  if (q) query.set("q", q);
  if (source) query.set("source", source);
  if (sort !== "recent") query.set("sort", sort);
  if (page > 0) query.set("page", String(page));
  query.set("size", String(PAGE_SIZE));

  const list = useQuery({
    queryKey: ["crm", "customers", query.toString()],
    queryFn: () => crmApi.customers(query),
    placeholderData: (previous) => previous,
  });
  const sources = useQuery({
    queryKey: ["crm", "customer-sources"],
    queryFn: () => crmApi.customerSources(),
  });

  function setFilter(key: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== "page") next.delete("page");
    setParams(next, { replace: true });
  }

  function onSearch(e: FormEvent) {
    e.preventDefault();
    setFilter("q", text.trim());
  }

  if (list.error instanceof ApiError && list.error.isForbidden)
    return <ForbiddenPage />;

  const data = list.data;
  const totalPages = data ? Math.ceil(data.total / data.size) : 0;
  const filtered = Boolean(q || source);

  return (
    <main className="page page-wide">
      <header className="page-header">
        <div>
          <h1>Customers</h1>
          <p className="page-subtitle">
            {data
              ? `${data.total} ${data.total === 1 ? "customer" : "customers"}${filtered ? " match" : ""}`
              : "Every customer of the dealership"}
          </p>
        </div>
      </header>

      <div className="toolbar">
        <form className="toolbar-search" role="search" onSubmit={onSearch}>
          <div className="field toolbar-field">
            <label htmlFor="customer-search">Search</label>
            <input
              id="customer-search"
              type="search"
              value={text}
              placeholder="Name, email, phone, postcode or registration"
              onChange={(e) => setText(e.target.value)}
            />
          </div>
          <button type="submit" className="button-secondary">
            Search
          </button>
        </form>
        <div className="field toolbar-field">
          <label htmlFor="customer-source">Lead source</label>
          <select
            id="customer-source"
            value={source}
            onChange={(e) => setFilter("source", e.target.value)}
          >
            <option value="">All sources</option>
            {(sources.data ?? []).map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </select>
        </div>
        <div className="field toolbar-field">
          <label htmlFor="customer-sort">Sort</label>
          <select
            id="customer-sort"
            value={sort}
            onChange={(e) =>
              setFilter(
                "sort",
                e.target.value === "recent" ? "" : e.target.value,
              )
            }
          >
            <option value="recent">Latest enquiry first</option>
            <option value="name">Name A to Z</option>
            <option value="leads">Most leads first</option>
          </select>
        </div>
        {filtered && (
          <button
            type="button"
            className="button-ghost"
            onClick={() => {
              setText("");
              setParams(
                new URLSearchParams(sort !== "recent" ? { sort } : {}),
                { replace: true },
              );
            }}
          >
            Clear filters
          </button>
        )}
      </div>

      {list.isLoading && <TableSkeleton rows={8} columns={8} />}
      {list.isError &&
        !(list.error instanceof ApiError && list.error.isForbidden) && (
          <ErrorState
            message="Could not load customers."
            onRetry={() => void list.refetch()}
          />
        )}
      {data && data.data.length === 0 && (
        <EmptyState
          title={filtered ? "No customers match" : "No customers yet"}
          description={
            filtered
              ? "Try another source or search."
              : "Customers appear here as enquiries arrive."
          }
        />
      )}
      {data && data.data.length > 0 && (
        <section className="card">
          <div className="table-wrap">
            <table className="data-table phone-rows customers-table">
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Address</th>
                  <th scope="col">Phone</th>
                  <th scope="col">Email</th>
                  <th scope="col">Registrations</th>
                  <th scope="col">Lead sources</th>
                  <th scope="col" className="num">
                    Leads
                  </th>
                  <th scope="col">Latest enquiry</th>
                </tr>
              </thead>
              <tbody>
                {data.data.map((c) => (
                  <tr key={c.publicId}>
                    <td>
                      <Link
                        className="row-link"
                        to={`/crm/customers/${c.publicId}`}
                      >
                        {c.name}
                      </Link>
                    </td>
                    <td>
                      {[c.address, c.postcode].filter(Boolean).join(", ") || (
                        <span className="text-subtle">None</span>
                      )}
                    </td>
                    <td>
                      {[c.mobile, c.telephone].filter(Boolean).join(", ") || (
                        <span className="text-subtle">None</span>
                      )}
                    </td>
                    <td>
                      {c.email ?? <span className="text-subtle">None</span>}
                    </td>
                    <td>
                      <div className="lead-tags">
                        {c.vrms.length === 0 && (
                          <span className="text-subtle">None</span>
                        )}
                        {c.vrms.map((v) => (
                          <RegPlate key={v} vrm={v} />
                        ))}
                      </div>
                    </td>
                    <td>
                      <div className="lead-tags">
                        {c.sources.map((s) => (
                          <SourceTag key={s} code={s} />
                        ))}
                      </div>
                    </td>
                    <td className="num">
                      {c.leads}
                      {c.openLeads > 0 && (
                        <span className="text-subtle">
                          {" "}
                          ({c.openLeads} open)
                        </span>
                      )}
                    </td>
                    <td>
                      {c.lastEnquiryAt ? (
                        formatDate(c.lastEnquiryAt)
                      ) : (
                        <span className="text-subtle">None</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager
            page={data.page}
            totalPages={totalPages}
            total={data.total}
            noun="customers"
            onPage={(p) => setFilter("page", p > 0 ? String(p) : "")}
          />
        </section>
      )}
    </main>
  );
}
