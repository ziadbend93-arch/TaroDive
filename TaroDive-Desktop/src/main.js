import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import "./style.css";

const $ = (id) => document.getElementById(id);
const state = { running: false, engineAvailable: false, unlisten: [] };

function logLine(text, kind = "info") {
  const box = $("log");
  const empty = box.querySelector(".log-empty");
  if (empty) empty.remove();
  const row = document.createElement("div");
  row.className = "log-line " + kind;
  const time = document.createElement("time");
  time.textContent = new Date().toLocaleTimeString();
  const message = document.createElement("span");
  message.textContent = text;
  row.append(time, message);
  box.append(row);
  box.scrollTop = box.scrollHeight;
}

function setRunning(value) {
  state.running = value;
  $("run-button").disabled = value;
  $("stop-button").disabled = !value;
  $("run-button").querySelector("span:first-child").textContent = value ? "Running…" : "Start task";
}

function storeSafeSettings() {
  const safe = {
    baseUrl: $("base-url").value.trim(),
    model: $("model").value.trim(),
    enginePath: $("engine-path").value.trim(),
    targetApp: $("target-app").value.trim(),
    scope: $("scope").value,
    mode: $("mode").value
  };
  try { localStorage.setItem("tarodive-desktop-settings", JSON.stringify(safe)); } catch { /* optional */ }
}

function loadSafeSettings() {
  try {
    const saved = JSON.parse(localStorage.getItem("tarodive-desktop-settings") || "{}");
    if (saved.baseUrl) $("base-url").value = saved.baseUrl;
    if (saved.model) $("model").value = saved.model;
    if (saved.enginePath) $("engine-path").value = saved.enginePath;
    if (saved.targetApp) $("target-app").value = saved.targetApp;
    if (saved.scope === "app" || saved.scope === "desktop") $("scope").value = saved.scope;
    if (["background", "dry-run", "guide"].includes(saved.mode)) $("mode").value = saved.mode;
  } catch { /* ignore an invalid local preference record */ }
}

async function refreshEngine() {
  try {
    const status = await invoke("engine_status");
    state.engineAvailable = status.available;
    if (!$("engine-path").value && status.path) $("engine-path").value = status.path;
    $("engine-indicator").classList.toggle("missing", !status.available);
    $("engine-label").textContent = status.available ? "Windows engine ready" : "Windows engine not found";
    $("engine-help").textContent = status.available
      ? "Detected: " + status.path
      : "Install Freefall v0.6.0 or select freefall-windows.exe manually.";
  } catch (error) {
    $("engine-label").textContent = "Engine check failed";
    logLine(String(error), "error");
  }
}

async function setupEvents() {
  state.unlisten.push(await listen("agent-log", (event) => {
    const item = event.payload || {};
    logLine(item.line || "", item.stream === "stderr" ? "error" : "output");
  }));
  state.unlisten.push(await listen("agent-finished", (event) => {
    setRunning(false);
    const code = event.payload?.exitCode;
    logLine(code === 0 ? "Task finished." : "Engine stopped with exit code " + String(code), code === 0 ? "success" : "error");
    refreshEngine();
  }));
}

function updateTaskControls() {
  const scope = $("scope").value;
  const mode = $("mode").value;
  const fullDesktop = scope === "desktop";
  $("target-app").disabled = fullDesktop;
  $("target-app").closest(".field").classList.toggle("field-disabled", fullDesktop);
  $("target-help").textContent = fullDesktop
    ? "No app filter. The primary display may include other visible windows."
    : "Executable name, not a full path. Example: notepad";
  $("mode").querySelector('option[value="background"]').disabled = fullDesktop;
  if (fullDesktop && mode === "background") $("mode").value = "dry-run";
  const selectedMode = $("mode").value;
  const labels = {
    "dry-run": fullDesktop ? "WHOLE DESKTOP · REVIEW" : "REVIEW ONLY",
    "guide": fullDesktop ? "WHOLE DESKTOP · GUIDE" : "GUIDE MODE",
    "background": "ACT IN SELECTED APP"
  };
  $("mode-chip").textContent = labels[selectedMode];
  $("mode-chip").classList.toggle("acting", selectedMode === "background");
  $("mode-help").textContent = selectedMode === "background"
    ? "Can type and use supported UI actions inside the selected app. The pointer stays put."
    : selectedMode === "guide"
      ? "The agent observes the chosen scope and provides guidance; it does not click or type."
      : "The agent observes and plans actions but does not click or type.";
  storeSafeSettings();
}
$("scope").addEventListener("change", updateTaskControls);
$("mode").addEventListener("change", updateTaskControls);
["base-url", "model", "engine-path", "target-app"].forEach((id) => $(id).addEventListener("change", storeSafeSettings));

$("run-button").addEventListener("click", async () => {
  const task = $("task").value.trim();
  const scope = $("scope").value;
  const targetApp = scope === "app" ? $("target-app").value.trim() : "";
  const mode = $("mode").value;
  const baseUrl = $("base-url").value.trim();
  const model = $("model").value.trim();
  const enginePath = $("engine-path").value.trim();
  const apiKey = $("api-key").value;

  if (!task) return logLine("Enter a task first.", "error");
  if (scope === "app" && !targetApp) return logLine("Enter the target application's executable name.", "error");
  if (scope === "desktop" && mode === "background") return logLine("Whole-desktop action mode is not supported by the current Freefall Windows engine. Choose Review or Guide.", "error");
  if (!enginePath) return logLine("Freefall Windows engine was not found. Install it or enter its path.", "error");

  const scopeLabel = scope === "desktop" ? "Primary display (all visible windows)" : "Selected app: " + targetApp;
  const actionLine = mode === "background"
    ? "TaroDive can interact with the selected application (typing and supported UI actions)."
    : mode === "guide"
      ? "TaroDive will inspect the chosen scope and provide guidance without clicking or typing."
      : "TaroDive will inspect and plan for the chosen scope without clicking or typing.";
  const disclosure = [
    "Before starting, review what will be shared:",
    "",
    "Scope: " + scopeLabel,
    "Mode: " + ({ "background": "Act inside selected app", "guide": "Guide only", "dry-run": "Review only" }[mode]),
    "Model: " + (model || "auto"),
    "Endpoint: " + baseUrl,
    "",
    (scope === "desktop" ? "The primary display and visible windows may be captured and sent to this endpoint." : "The selected app's screen frames and accessibility information may be sent to this endpoint."),
    "Freefall also keeps a local session log (task text, model replies and action events) in TaroDive's app-data folder.",
    actionLine,
    "",
    "Continue?"
  ].join("\n");
  if (!window.confirm(disclosure)) return;

  storeSafeSettings();
  setRunning(true);
  logLine("Starting text task in " + (scope === "desktop" ? "the primary display" : targetApp) + "…");
  try {
    await invoke("start_agent", {
      request: {
        task,
        targetApp,
        mode,
        baseUrl,
        model: model || "auto",
        apiKey,
        enginePath
      }
    });
    $("api-key").value = "";
  } catch (error) {
    setRunning(false);
    logLine(String(error), "error");
  }
});

$("stop-button").addEventListener("click", async () => {
  try {
    await invoke("stop_agent");
    logLine("Stop signal sent.");
  } catch (error) {
    logLine(String(error), "error");
  }
});

$("clear-log").addEventListener("click", () => {
  $("log").innerHTML = '<div class="log-empty">Your task output will appear here.</div>';
});

$("task").addEventListener("keydown", (event) => {
  if ((event.ctrlKey || event.metaKey) && event.key === "Enter") {
    event.preventDefault();
    if (!$("run-button").disabled) $("run-button").click();
  }
});

window.addEventListener("beforeunload", () => state.unlisten.forEach((fn) => fn()));

loadSafeSettings();
updateTaskControls();
setupEvents().then(refreshEngine).catch((error) => logLine(String(error), "error"));
