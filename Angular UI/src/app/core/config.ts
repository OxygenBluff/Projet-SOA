export const CONFIG = {
  // Every call goes through the dev proxy (proxy.conf.json), so there is no CORS to configure.
  apiBase: '/api',

  heartbeat: {
    // Turn on once the Session Guarding service exists (POST /sessions/heartbeat on port 8084).
    enabled: false,
    intervalMs: 2000,
    timeoutMs: 1500,
    maxMisses: 3,
  },

  // Shows a "Simulate panic" button in the top bar for demos. Remove for the final build.
  devTools: true,

  // The access token is renewed this long before it expires.
  refreshMarginMs: 60_000,
};
