#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use serde::{Deserialize, Serialize};
use std::{
    env,
    fs,
    io::{BufRead, BufReader, Read},
    path::PathBuf,
    process::{Child, Command, Stdio},
    sync::Mutex,
    thread,
    time::Duration,
};
use tauri::{AppHandle, Emitter, Manager, State};
use url::Url;

#[derive(Default)]
struct AgentState {
    child: Mutex<Option<Child>>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct EngineStatus {
    available: bool,
    path: Option<String>,
    candidates: Vec<String>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct AgentLog {
    stream: String,
    line: String,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct AgentFinished {
    exit_code: Option<i32>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct StartRequest {
    task: String,
    target_app: String,
    mode: String,
    base_url: String,
    model: String,
    api_key: String,
    engine_path: String,
}

fn engine_candidates(app: &AppHandle) -> Vec<PathBuf> {
    let mut out = Vec::new();

    if let Some(path) = env::var_os("TARODIVE_FREEFALL_EXE") {
        out.push(PathBuf::from(path));
    }

    if let Ok(resource_dir) = app.path().resource_dir() {
        out.push(resource_dir.join("engine").join("bin").join("freefall-windows.exe"));
    }

    if let Ok(current) = env::current_exe() {
        if let Some(parent) = current.parent() {
            out.push(parent.join("freefall-windows.exe"));
            out.push(parent.join("engine").join("bin").join("freefall-windows.exe"));
        }
    }

    for variable in ["ProgramFiles", "ProgramW6432"] {
        if let Some(root) = env::var_os(variable) {
            out.push(PathBuf::from(root).join("Freefall").join("bin").join("freefall-windows.exe"));
        }
    }

    out
}

fn has_bundled_brain(engine: &std::path::Path) -> bool {
    engine
        .parent()
        .and_then(|bin| bin.parent())
        .map(|install| install.join("brain").join("python").join("python.exe").is_file())
        .unwrap_or(false)
}

fn resolve_engine(app: &AppHandle, override_path: &str) -> Result<PathBuf, String> {
    if !override_path.trim().is_empty() {
        let path = PathBuf::from(override_path.trim());
        if path.file_name().and_then(|name| name.to_str()) != Some("freefall-windows.exe") {
            return Err("Engine path must point to freefall-windows.exe.".into());
        }
        if !path.is_file() {
            return Err("The selected freefall-windows.exe file does not exist.".into());
        }
        if !has_bundled_brain(&path) {
            return Err("The selected engine has no bundled Python brain. Install the complete Freefall v0.6.0 MSI; copying only the EXE does not work.".into());
        }
        return Ok(path);
    }

    engine_candidates(app)
        .into_iter()
        .find(|path| path.is_file() && has_bundled_brain(path))
        .ok_or_else(|| {
            "Complete Freefall Windows engine was not found. Install the official v0.6.0 MSI (including its brain runtime), or select its bin\\freefall-windows.exe.".into()
        })
}

#[tauri::command]
fn engine_status(app: AppHandle) -> EngineStatus {
    let candidates = engine_candidates(&app);
    let found = candidates
        .iter()
        .find(|path| path.is_file() && has_bundled_brain(path))
        .cloned();
    EngineStatus {
        available: found.is_some(),
        path: found.map(|path| path.to_string_lossy().into_owned()),
        candidates: candidates.iter().map(|path| path.to_string_lossy().into_owned()).collect(),
    }
}

fn validate_base_url(raw: &str) -> Result<String, String> {
    let trimmed = raw.trim();
    let parsed = Url::parse(trimmed).map_err(|_| "Enter a valid FreeLLMAPI base URL.".to_string())?;
    if !matches!(parsed.scheme(), "http" | "https") || parsed.host_str().is_none() {
        return Err("The API URL must use HTTP or HTTPS.".into());
    }
    if !parsed.username().is_empty() || parsed.password().is_some() {
        return Err("Do not put credentials inside the API URL; use the token field.".into());
    }
    if parsed.query().is_some() || parsed.fragment().is_some() {
        return Err("The API URL must not contain a query or fragment.".into());
    }
    if !parsed.path().trim_end_matches('/').ends_with("/v1") {
        return Err("The API base URL must end in /v1.".into());
    }
    if parsed.scheme() == "http" {
        let host = parsed.host_str().unwrap_or_default().to_ascii_lowercase();
        let normalized_host = host.trim_start_matches('[').trim_end_matches(']');
        let loopback = normalized_host == "localhost"
            || normalized_host == "127.0.0.1"
            || normalized_host == "::1"
            || normalized_host.ends_with(".localhost");
        if !loopback {
            return Err("Use HTTPS for a remote API. Plain HTTP is allowed only for localhost.".into());
        }
    }
    Ok(trimmed.trim_end_matches('/').to_string())
}

fn validate_target_app(value: &str) -> Result<String, String> {
    let name = value.trim();
    if name.is_empty()
        || name.len() > 80
        || !name.chars().all(|ch| ch.is_ascii_alphanumeric() || matches!(ch, '.' | '_' | '-'))
    {
        return Err("Target application must be a simple executable name, such as notepad or CalculatorApp.".into());
    }
    Ok(name.to_string())
}

fn validate_model(value: &str) -> Result<String, String> {
    let model = value.trim();
    if model.is_empty()
        || model.len() > 160
        || !model.chars().all(|ch| ch.is_ascii_alphanumeric() || matches!(ch, '.' | '_' | '-' | '/' | ':'))
        || model.starts_with('/')
        || model.ends_with('/')
        || model.contains("//")
    {
        return Err("Model name contains unsupported characters.".into());
    }
    Ok(model.to_string())
}

fn forward_pipe<R: Read + Send + 'static>(reader: R, app: AppHandle, stream: &'static str) {
    thread::spawn(move || {
        for line in BufReader::new(reader).lines().flatten() {
            let _ = app.emit(
                "agent-log",
                AgentLog {
                    stream: stream.to_string(),
                    line,
                },
            );
        }
    });
}

#[tauri::command]
fn start_agent(
    app: AppHandle,
    state: State<'_, AgentState>,
    request: StartRequest,
) -> Result<u32, String> {
    let task = request.task.trim();
    if task.is_empty() || task.len() > 4000 {
        return Err("Task must contain between 1 and 4000 characters.".into());
    }

    let target_app = if request.target_app.trim().is_empty() {
        None
    } else {
        Some(validate_target_app(&request.target_app)?)
    };
    let mode = match request.mode.as_str() {
        "dry-run" => "dry-run",
        "guide" => "guide",
        "background" => "background",
        _ => return Err("Unsupported execution mode.".into()),
    };
    if mode == "background" && target_app.is_none() {
        return Err("Background actions require one selected application. Whole-desktop action mode is not supported by this Windows engine.".into());
    }
    let model = validate_model(&request.model)?;
    let base_url = validate_base_url(&request.base_url)?;
    if request.api_key.len() > 4096 {
        return Err("The API token is too long.".into());
    }

    let engine = resolve_engine(&app, &request.engine_path)?;
    let data_dir = app
        .path()
        .app_data_dir()
        .map_err(|error| format!("Cannot resolve TaroDive data directory: {error}"))?
        .join("freefall");
    let runs_dir = data_dir.join("runs");
    fs::create_dir_all(&runs_dir).map_err(|error| format!("Cannot create local session-log directory: {error}"))?;

    let mut command = Command::new(&engine);
    command
        .current_dir(&data_dir)
        .arg("--mode")
        .arg(mode);
    if let Some(app_name) = target_app.as_deref() {
        command.arg("--private").arg(app_name);
    }
    command
        .arg("--text")
        .arg(task)
        .arg("--seconds")
        .arg("300")
        // The GUI disclosure is shown before this process is started.
        .arg("--yes")
        .env("FREEFALL_PROVIDER", format!("openai-compatible:{model}"))
        .env("FREEFALL_OPENAI_COMPATIBLE_BASE_URL", base_url)
        .env("FREEFALL_DECIDER", "local")
        .env("FREEFALL_DATA_DIR", &data_dir)
        .env("FREEFALL_RUNS_DIR", &runs_dir)
        // Do not let unrelated credentials silently select another provider.
        .env_remove("OPENAI_API_KEY")
        .env_remove("ANTHROPIC_API_KEY")
        .env_remove("CLAUDE_API_KEY")
        .env_remove("GEMINI_API_KEY")
        .env_remove("GOOGLE_API_KEY")
        .env_remove("OPENROUTER_API_KEY")
        .env_remove("DEEPSEEK_API_KEY")
        .env_remove("AI_GATEWAY_API_KEY")
        .env_remove("OLLAMA_API_KEY")
        .env_remove("TYPESAFE_API_KEY")
        .env_remove("DASHSCOPE_API_KEY")
        .env_remove("LIQUID_API_KEY")
        .env_remove("DEEPGRAM_API_KEY");

    if request.api_key.is_empty() {
        command.env_remove("OPENAI_COMPATIBLE_API_KEY");
    } else {
        command.env("OPENAI_COMPATIBLE_API_KEY", request.api_key);
    }

    let mut child_guard = state.child.lock().map_err(|_| "Agent process state is unavailable.".to_string())?;
    if let Some(existing) = child_guard.as_mut() {
        match existing.try_wait() {
            Ok(None) => return Err("A TaroDive task is already running.".into()),
            Ok(Some(_)) | Err(_) => {
                child_guard.take();
            }
        }
    }

    let mut child = command
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .stdin(Stdio::null())
        .spawn()
        .map_err(|error| format!("Could not start Freefall Windows engine: {error}"))?;

    let pid = child.id();
    if let Some(stdout) = child.stdout.take() {
        forward_pipe(stdout, app.clone(), "stdout");
    }
    if let Some(stderr) = child.stderr.take() {
        forward_pipe(stderr, app.clone(), "stderr");
    }
    *child_guard = Some(child);
    drop(child_guard);

    let monitor_app = app.clone();
    thread::spawn(move || loop {
        let finished: Option<Option<i32>> = {
            let state = monitor_app.state::<AgentState>();
            let mut guard = match state.child.lock() {
                Ok(guard) => guard,
                Err(_) => break,
            };

            let wait_result = match guard.as_mut() {
                Some(child) => child.try_wait(),
                None => break,
            };

            match wait_result {
                Ok(Some(status)) => {
                    let code = status.code();
                    guard.take();
                    Some(Some(code))
                }
                Err(_) => {
                    guard.take();
                    Some(None)
                }
                Ok(None) => None,
            }
        };

        if let Some(exit_code) = finished {
            let _ = monitor_app.emit("agent-finished", AgentFinished { exit_code });
            break;
        }
        thread::sleep(Duration::from_millis(250));
    });

    let _ = app.emit("agent-log", AgentLog {
        stream: "system".into(),
        line: format!("Freefall engine started (pid {pid})."),
    });
    Ok(pid)
}

#[tauri::command]
fn stop_agent(state: State<'_, AgentState>) -> Result<(), String> {
    let mut guard = state.child.lock().map_err(|_| "Agent process state is unavailable.".to_string())?;
    if let Some(child) = guard.as_mut() {
        child.kill().map_err(|error| format!("Could not stop the task: {error}"))?;
    }
    Ok(())
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .manage(AgentState::default())
        .invoke_handler(tauri::generate_handler![engine_status, start_agent, stop_agent])
        .run(tauri::generate_context!())
        .expect("error while running TaroDive Desktop");
}

