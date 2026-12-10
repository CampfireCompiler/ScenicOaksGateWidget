// Scenic Oaks Gate (unofficial): iPhone setup page.
// Runs entirely in the browser. Talks only to Gate Sentry (the page's
// Content-Security-Policy blocks every other host). Nothing is stored.
"use strict";

// iCloud link to the shared "Open Gate" shortcut. Leave empty until published.
const SHORTCUT_URL = "https://www.icloud.com/shortcuts/82de7fdb789b418395e78344306139af";

const BASE = "https://gatesentry.herokuapp.com";
// Gate Sentry's public client keys (the same ones its own app ships with).
const APP_ID = "iKSHEDKHIQr4rM2tH2NlNQ6Eh5CAdFLgvztTv6Ci";
const JS_KEY = "nEIo4jcgBKldVGXLtAOm13CETimYiBqsua0bEQkH";
const SCENIC_OAKS = "hI5cdTxlBX";
const RESIDENT_GATE = 2; // Scenic Oaks Main Gate (resident)

const $ = (id) => document.getElementById(id);
const status = (msg, kind) => { $("status").textContent = msg || ""; $("status").className = kind || ""; };
const show = (id) => { for (const s of ["step-email", "step-code", "step-key"]) $(s).hidden = s !== id; };

async function post(path, body, headers) {
  const res = await fetch(BASE + path, {
    method: "POST",
    headers: Object.assign({ "Content-Type": "application/json" }, headers || {}),
    body: JSON.stringify(body),
    credentials: "omit",
    referrerPolicy: "no-referrer",
  });
  let data = {};
  try { data = await res.json(); } catch (_) { /* non-JSON error page */ }
  return data;
}

const auth = (path, body) => post(path, body, { "X-Client-Type": "mobile" });
const parseGet = (path, token, extra) => post("/parse/" + path, Object.assign({
  _ApplicationId: APP_ID, _JavaScriptKey: JS_KEY, _SessionToken: token, _method: "GET",
}, extra || {}));

async function busy(button, fn) {
  button.disabled = true;
  try { await fn(); }
  catch (e) { status("Couldn't reach Gate Sentry. Check your connection and try again.", "error"); }
  finally { button.disabled = false; }
}

$("send").addEventListener("click", () => busy($("send"), async () => {
  const email = $("email").value.trim().toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) { status("Enter a valid email address.", "error"); return; }
  status("Sending code...");
  const r = await auth("/auth/verify/request", { identifier: email, channel: "email" });
  if (!r.success) { status(r.message || "Couldn't send a code to that email.", "error"); return; }
  status("Code sent. Check your email.", "ok");
  show("step-code");
  $("code").focus();
}));

$("verify").addEventListener("click", () => busy($("verify"), async () => {
  const code = $("code").value.trim();
  if (!code) { status("Enter the code from your email.", "error"); return; }
  status("Signing in...");
  const r = await auth("/auth/verify/confirm", { credential: code });
  if (!r.success || !r.token) { status(r.message || "That code didn't work. Check it, or request a new one.", "error"); return; }

  status("Finding your household...");
  const me = await parseGet("users/me", r.token);
  const hostId = me && me.hostId && me.hostId.objectId;
  if (!hostId) { status("Signed in, but no household is linked to this account.", "error"); return; }

  const host = await parseGet("classes/Hosts/" + encodeURIComponent(hostId), r.token, { include: "pcommunityId" });
  const community = host && host.pcommunityId && host.pcommunityId.objectId;
  if (community !== SCENIC_OAKS) {
    status("This account isn't a Scenic Oaks household, so this shortcut won't open its gate.", "error");
    return;
  }

  // The gate key is the complete body of the open-gate request, so the
  // shortcut only has to send it to /solo/v2.
  $("key").value = JSON.stringify({
    communityId: SCENIC_OAKS, hostId: hostId, userId: r.userId || me.objectId,
    sessionToken: r.token, gateId: RESIDENT_GATE, triggerType: "key",
  });
  $("code").value = "";
  $("key-copy").hidden = false;
  if (SHORTCUT_URL) { $("add-shortcut").href = SHORTCUT_URL; $("add-steps").hidden = false; }
  else { $("build-steps").hidden = false; }
  status("");
  show("step-key");
}));

// A household member who already has a key skips sign-in entirely.
$("have-key").addEventListener("click", () => {
  $("key-copy").hidden = true;
  if (SHORTCUT_URL) { $("add-shortcut").href = SHORTCUT_URL; $("add-steps").hidden = false; }
  else { $("build-steps").hidden = false; }
  status("");
  show("step-key");
});

$("restart").addEventListener("click", () => { $("code").value = ""; status(""); show("step-email"); $("email").focus(); });

$("copy").addEventListener("click", async () => {
  try { await navigator.clipboard.writeText($("key").value); }
  catch (_) { $("key").select(); document.execCommand("copy"); }
  status("Gate key copied.", "ok");
});

$("email").addEventListener("keydown", (e) => { if (e.key === "Enter") $("send").click(); });
$("code").addEventListener("keydown", (e) => { if (e.key === "Enter") $("verify").click(); });
