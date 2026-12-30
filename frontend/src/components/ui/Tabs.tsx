import { type KeyboardEvent, type ReactNode, useEffect, useRef, useState } from "react";

export type TabItem<T extends string = string> = {
  id: T;
  label: string;
  icon?: ReactNode;
  /** How many things the tab holds; nothing shows for none. */
  count?: number | undefined;
  /** What needs attention behind the tab, such as "2 overdue". */
  alert?: string | undefined;
};

/** How much of the neighbouring tab stays in view when the row scrolls. */
const PEEK_PX = 44;

const tabId = (group: string, id: string) => `${group}-tab-${id}`;
const panelId = (group: string, id: string) => `${group}-panel-${id}`;

/**
 * A row of tabs with the open one underlined (ADR-158). One Tab stop, as WAI-ARIA describes: the
 * arrow keys, Home and End move along the row and open the tab they reach. A row that is too long for
 * the screen scrolls sideways inside itself.
 */
export default function Tabs<T extends string>({
  group,
  label,
  tabs,
  active,
  onChange,
}: {
  /** Ties the tabs to their panels; unique on the page. */
  group: string;
  label: string;
  tabs: readonly TabItem<T>[];
  active: T;
  onChange: (id: T) => void;
}) {
  const row = useRef<HTMLDivElement>(null);

  // On a narrow screen the open tab may be out of sight; only the row moves, never the page.
  useEffect(() => {
    const box = row.current?.getBoundingClientRect();
    const tab = row.current
      ?.querySelector("[aria-selected=true]")
      ?.getBoundingClientRect();
    if (!row.current || !box || !tab) return;
    if (tab.left < box.left + PEEK_PX)
      row.current.scrollLeft -= box.left + PEEK_PX - tab.left;
    else if (tab.right > box.right - PEEK_PX)
      row.current.scrollLeft += tab.right - (box.right - PEEK_PX);
  }, [active]);

  function onKeyDown(e: KeyboardEvent) {
    const at = tabs.findIndex((t) => t.id === active);
    const to = {
      ArrowRight: (at + 1) % tabs.length,
      ArrowLeft: (at - 1 + tabs.length) % tabs.length,
      Home: 0,
      End: tabs.length - 1,
    }[e.key];
    const next = to === undefined ? undefined : tabs[to];
    if (!next) return;
    e.preventDefault();
    onChange(next.id);
    row.current
      ?.querySelector<HTMLElement>(`#${CSS.escape(tabId(group, next.id))}`)
      ?.focus();
  }

  return (
    <div className="tabs" role="tablist" aria-label={label} ref={row}>
      {tabs.map((t) => (
        <button
          key={t.id}
          type="button"
          role="tab"
          id={tabId(group, t.id)}
          className="tabs-tab"
          aria-selected={t.id === active}
          aria-controls={panelId(group, t.id)}
          tabIndex={t.id === active ? 0 : -1}
          onClick={() => onChange(t.id)}
          onKeyDown={onKeyDown}
        >
          {t.icon}
          {t.label}
          {!!t.count && <span className="tabs-count">{t.count}</span>}
          {t.alert && <span className="tabs-alert">{t.alert}</span>}
        </button>
      ))}
    </div>
  );
}

/**
 * What a tab shows. It is drawn when its tab is first opened and then only hidden, so a link that is
 * shown once, a half-typed value or the place someone scrolled to is still there on the way back.
 */
export function TabPanel({
  group,
  id,
  active,
  className = "",
  children,
}: {
  group: string;
  id: string;
  active: boolean;
  className?: string;
  children: ReactNode;
}) {
  const [opened, setOpened] = useState(active);
  if (active && !opened) setOpened(true);
  return (
    <div
      role="tabpanel"
      id={panelId(group, id)}
      aria-labelledby={tabId(group, id)}
      className={`tabs-panel ${className}`.trim()}
      hidden={!active}
      // It may scroll by itself, so the keyboard can reach it (WCAG 2.1.1).
      tabIndex={0}
    >
      {(active || opened) && children}
    </div>
  );
}
