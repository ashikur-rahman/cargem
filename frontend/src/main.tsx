import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import App from "./app/App";
import { startTheme } from "./lib/theme";
import "./styles/fonts.css";
import "./styles/tokens.css";
import "./styles/app.css";
import "./styles/admin.css";
import "./styles/crm.css";
import "./styles/board.css";
import "./styles/schedule.css";
import "./styles/stage-details.css";
import "./styles/dashboard.css";
import "./styles/lead.css";
import "./styles/chat.css";
import "./styles/theme.css";
import "./styles/phone.css";

startTheme();

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // A 401 means "signed out", not a transient failure; retrying cannot help.
      retry: (failureCount, error) => {
        const status = (error as { status?: number } | null)?.status;
        if (status === 401 || status === 403 || status === 404) return false;
        return failureCount < 2;
      },
      refetchOnWindowFocus: false,
      staleTime: 30_000,
    },
  },
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <App />
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
);
