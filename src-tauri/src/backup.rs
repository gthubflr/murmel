//! Export und Import der Einstellungen als verschlüsselte Datei. Verschlüsselt wird in
//! Kotlin (`SettingsBackup`, AES-256-GCM, Schlüssel aus dem Passwort); hier wird nur der
//! Inhalt zusammengestellt und wieder eingelesen.

use crate::android_bridge as bridge;
use crate::murmel_settings::{self, MurmelSettings};
use crate::managers::model::ModelManager;
use serde::{Deserialize, Serialize};
use specta::Type;
use std::sync::Arc;
use tauri::{AppHandle, Manager};

const FORMAT: u32 = 1;
const MIN_PASSWORD: usize = 6;

#[derive(Serialize, Deserialize, Default)]
#[serde(default)]
struct Backup {
    format: u32,
    murmel: MurmelSettings,
    /// Gewähltes Sprachmodell (die Modelldatei selbst ist nicht enthalten).
    model: String,
}

/// Ergebnis des Imports: die übernommenen Einstellungen und ggf. ein Hinweis.
#[derive(Serialize, Type)]
pub struct ImportResult {
    pub settings: MurmelSettings,
    pub note: Option<String>,
}

fn check_password(password: &str) -> Result<(), String> {
    if password.chars().count() < MIN_PASSWORD {
        return Err(format!("Das Passwort braucht mindestens {MIN_PASSWORD} Zeichen"));
    }
    Ok(())
}

/// Fragt den Speicherort per Android-Dateidialog und schreibt die verschlüsselte Datei.
#[tauri::command]
#[specta::specta]
pub async fn export_backup(app: AppHandle, password: String) -> Result<(), String> {
    check_password(&password)?;
    tauri::async_runtime::spawn_blocking(move || {
        let backup = Backup {
            format: FORMAT,
            murmel: murmel_settings::current(),
            model: crate::settings::get_settings(&app).selected_model,
        };
        let json = serde_json::to_string(&backup).map_err(|e| e.to_string())?;
        let result = bridge::act_raw(
            &app,
            "backupExport",
            serde_json::json!({ "json": json, "password": password }),
        )?;
        if result.ok {
            Ok(())
        } else {
            Err(result.message.unwrap_or_else(|| "Export fehlgeschlagen".into()))
        }
    })
    .await
    .map_err(|e| e.to_string())?
}

/// Kopiert die Datei eines geladenen Modells per Android-Dateidialog an einen Ort deiner Wahl.
#[tauri::command]
#[specta::specta]
pub async fn export_model(app: AppHandle, model_id: String) -> Result<(), String> {
    tauri::async_runtime::spawn_blocking(move || {
        let manager = app.state::<Arc<ModelManager>>();
        let path = manager.get_model_path(&model_id).map_err(|e| e.to_string())?;
        let name = path
            .file_name()
            .and_then(|n| n.to_str())
            .ok_or("Dateiname unbekannt")?
            .to_string();
        let result = bridge::act_raw(
            &app,
            "modelExport",
            serde_json::json!({ "path": path.to_string_lossy(), "name": name }),
        )?;
        if result.ok {
            Ok(())
        } else {
            Err(result.message.unwrap_or_else(|| "Sichern fehlgeschlagen".into()))
        }
    })
    .await
    .map_err(|e| e.to_string())?
}

/// Antwort von Kotlin beim Einlesen: Name der Datei, ihre Prüfsumme und der Zwischenspeicher.
#[derive(Deserialize)]
struct Imported {
    name: String,
    sha256: String,
    tmp: String,
}

/// Liest eine Modelldatei (.gguf/.bin) per Android-Dateidialog ein. Gehört sie zum Katalog,
/// wird die Prüfsumme kontrolliert. Gibt einen Hinweistext zurück.
#[tauri::command]
#[specta::specta]
pub async fn import_model(app: AppHandle) -> Result<String, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let manager = app.state::<Arc<ModelManager>>();
        let dir = manager.models_dir().to_path_buf();
        let result = bridge::act_raw(
            &app,
            "modelImport",
            serde_json::json!({ "dir": dir.to_string_lossy() }),
        )?;
        if !result.ok {
            return Err(result.message.unwrap_or_else(|| "Einlesen fehlgeschlagen".into()));
        }
        let imported: Imported = serde_json::from_str(&result.json.ok_or("Keine Antwort")?)
            .map_err(|_| "Antwort nicht lesbar".to_string())?;
        let tmp = std::path::PathBuf::from(&imported.tmp);
        let discard = |reason: &str| {
            let _ = std::fs::remove_file(&tmp);
            Err(reason.to_string())
        };

        let name = imported.name;
        let valid_name = !name.contains('/')
            && !name.contains('\\')
            && !name.contains("..")
            && (name.ends_with(".gguf") || name.ends_with(".bin"));
        if !valid_name {
            return discard("Das ist keine Modelldatei (.gguf oder .bin)");
        }
        // Bekanntes Katalog-Modell: Prüfsumme muss stimmen.
        let expected = crate::catalog::file_in_catalog(&name, None).and_then(|(descriptor, _)| {
            match &descriptor.source {
                crate::managers::model::ModelSource::HuggingFace { repo_id, .. } => {
                    crate::catalog::mirror_fallbacks(&format!("{repo_id}/{name}"))
                        .into_iter()
                        .next()
                        .map(|m| m.sha256)
                }
                _ => None,
            }
        });
        let note = match expected {
            Some(sha) if !sha.eq_ignore_ascii_case(&imported.sha256) => {
                return discard("Prüfsumme stimmt nicht: Datei beschädigt oder falsche Datei");
            }
            Some(_) => "Prüfsumme bestätigt",
            None => "Unbekanntes Modell, Prüfsumme nicht prüfbar",
        };
        let target = dir.join(&name);
        if target.exists() {
            return discard("Ein Modell mit diesem Dateinamen gibt es schon");
        }
        std::fs::rename(&tmp, &target).map_err(|e| format!("Datei ablegen: {e}"))?;
        manager.rescan_local_models().map_err(|e| e.to_string())?;
        Ok(format!("„{name}“ eingelesen. {note}."))
    })
    .await
    .map_err(|e| e.to_string())?
}

/// Fragt die Datei per Android-Dateidialog, entschlüsselt sie und übernimmt die Einstellungen.
#[tauri::command]
#[specta::specta]
pub async fn import_backup(app: AppHandle, password: String) -> Result<ImportResult, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let result =
            bridge::act_raw(&app, "backupImport", serde_json::json!({ "password": password }))?;
        if !result.ok {
            return Err(result.message.unwrap_or_else(|| "Import fehlgeschlagen".into()));
        }
        let json = result.json.ok_or("Die Datei ist leer")?;
        let backup: Backup =
            serde_json::from_str(&json).map_err(|_| "Die Sicherung ist beschädigt".to_string())?;
        if backup.format == 0 || backup.format > FORMAT {
            return Err("Die Sicherung stammt von einer neueren Version".into());
        }
        let settings = murmel_settings::set_murmel_settings(app.clone(), backup.murmel)?;
        let note = if backup.model.is_empty() {
            None
        } else {
            crate::commands::models::switch_active_model(&app, &backup.model)
                .err()
                .map(|_| {
                    format!(
                        "Das Modell „{}“ ist hier noch nicht geladen. Bitte unter „Modelle“ laden.",
                        backup.model
                    )
                })
        };
        Ok(ImportResult { settings, note })
    })
    .await
    .map_err(|e| e.to_string())?
}
