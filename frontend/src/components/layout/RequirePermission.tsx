import type { ReactNode } from "react";
import { Navigate } from "react-router-dom";
import { useSession } from "@/lib/permissions";

/**
 * Route-level permission guard.
 *
 * Renders the 403 page instead of the protected component when the session lacks the permission, so
 * the user sees an honest explanation rather than a screen whose every request fails. This is a
 * usability measure only: the API checks the same permission independently, and a user who bypasses
 * the guard still receives 403 from every endpoint.
 */
export default function RequirePermission({
  permission,
  children,
}: {
  /** One permission, or several of which any one is enough. */
  permission: string | string[];
  children: ReactNode;
}) {
  const { permissions } = useSession();
  const allowed = (Array.isArray(permission) ? permission : [permission]).some((p) => permissions.has(p));
  if (!allowed) {
    return <Navigate to="/403" replace />;
  }
  return <>{children}</>;
}
