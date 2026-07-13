import {
  clearServerSession,
  restoreSessionFromCookie,
} from "~/composables/sessionRestore";
import { resolveTenantSlug } from "~/composables/tenantResolution";
import { useAuthStore } from "~/stores/auth";

/**
 * Restores the in-memory access token from the HttpOnly refresh cookie before
 * the first render. This keeps session state out of JS-readable storage while
 * still allowing clean reload/redeploy recovery through the backend refresh flow.
 */
export default defineNuxtPlugin(async () => {
  const auth = useAuthStore();
  const { fetchStatus } = useOnboarding();
  const isDev = Boolean(import.meta.dev);
  const config = useRuntimeConfig();
  const requestUrl = new URL(globalThis.location.href);
  const tenantSlug = resolveTenantSlug({
    hostname: requestUrl.host,
    queryTenant: requestUrl.searchParams.get("tenant"),
    isDev,
  });

  auth.hydrateTenantSlug();
  if (!auth.tenantSlug && tenantSlug) {
    auth.setTenantSlug(tenantSlug);
  }

  const status = await fetchStatus();
  if (status?.tenantSlug) {
    auth.setTenantSlug(status.tenantSlug);
  }

  try {
    await restoreSessionFromCookie(
      auth,
      config.public.apiContractVersion,
      false,
    );
  } catch {
    try {
      await clearServerSession(auth.tenantSlug);
    } catch (error) {
      console.error("Failed to clear server session after restore failure", error);
    }
    auth.clearAuth();
    if (!auth.tenantSlug && tenantSlug) {
      auth.setTenantSlug(tenantSlug);
    }
  } finally {
    auth.markSessionInitialized();
  }
});
