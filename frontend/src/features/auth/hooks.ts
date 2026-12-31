import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ApiError } from "@/lib/api-client";
import { fetchMe, login as loginRequest, logout as logoutRequest } from "./api";
import type { MeResponse } from "./types";

export const sessionKey = ["session", "me"] as const;

/**
 * The current session.
 *
 * A 401 is not an error condition here: it means "not signed in", which the router handles by
 * redirecting to the login page. Treating it as an error would surface a scary toast on first load.
 */
export function useSessionQuery() {
  return useQuery<MeResponse | null>({
    queryKey: sessionKey,
    queryFn: async () => {
      try {
        return await fetchMe();
      } catch (error) {
        if (error instanceof ApiError && error.isUnauthenticated) {
          return null;
        }
        throw error;
      }
    },
    staleTime: 30_000,
    retry: false,
  });
}

export function useLoginMutation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      identifier,
      password,
      totpCode,
    }: {
      identifier: string;
      password: string;
      totpCode?: string;
    }) => loginRequest(identifier, password, totpCode),
    onSuccess: async () => {
      // Nothing read by whoever used this browser before is shown to the person signing in.
      queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== sessionKey[0] });
      // Wait for /me to resolve before the caller navigates. If we navigate first, the route guard
      // still sees the previous "signed out" state and bounces the user back to /login.
      await queryClient.invalidateQueries({ queryKey: sessionKey });
      await queryClient.refetchQueries({ queryKey: sessionKey });
    },
  });
}

export function useLogoutMutation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: logoutRequest,
    onSuccess: () => {
      queryClient.setQueryData(sessionKey, null);
      queryClient.clear();
    },
  });
}
