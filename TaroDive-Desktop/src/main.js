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
    if (saved.mode === "background" || saved.mode === "dry-run") $("mode").value = saved.mode;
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

$("mode").addEventListener("change", () => {
  $("mode-chip").textContent = $("mode").value === "background" ? "ACT IN SELECTED APP" : "REVIEW ONLY";
  $("mode-chip").classList.toggle("acting", $("mode").value === "background");
  storeSafeSettings();
});
["base-url", "model", "engine-path", "target-app"].forEach((id) => $(id).addEventListener("change", storeSafeSettings));

$("run-button").addEventListener("click", async () => {
  const task = $("task").value.trim();
  const targetApp = $("target-app").value.trim();
  const mode = $("mode").value;
  const baseUrl = $("base-url").value.trim();
  const model = $("model").value.trim();
  const enginePath = $("engine-path").value.trim();
  const apiKey = $("api-key").value;

  if (!task) return logLine("Enter a task first.", "error");
  if (!targetApp) return logLine("A target application is required.", "error");
  if (!enginePath) return logLine("Freefall Windows engine was not found. Install it or enter its path.", "error");

  const actionLine = mode === "background"
    ? "TaroDive can interact with the selected application (typing and UI actions)."
    : "TaroDive will inspect the selected application but will not click, type, or press keys.";
  const disclosure = [
    "Before starting, review what will be shared:",
    "",
    "Target app: " + targetApp,
    "Mode: " + (mode === "background" ? "Act inside selected app" : "Review only"),
    "Model: " + (model || "auto"),
    "Endpoint: " + baseUrl,
    "",
    "The selected app's screen frames and accessibility information may be sent to this endpoint.",
    "Freefall also keeps a local session log (task text, model replies and action events) in TaroDive's app-data folder.",
    actionLine,
    "",
    "Continue?"
  ].join("\n");
  if (!window.confirm(disclosure)) return;

  storeSafeSettings();
  setRunning(true);
  logLine("Starting task in " + targetApp + "…");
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

window.addEventListener("beforeunload", () => state.unlisten.forEach((fn) => fn()));

loadSafeSettings();
$("mode-chip").textContent = $("mode").value === "background" ? "ACT IN SELECTED APP" : "REVIEW ONLY";
$("mode-chip").classList.toggle("acting", $("mode").value === "background");
setupEvents().then(refreshEngine).catch((error) => logLine(String(error), "error"));
