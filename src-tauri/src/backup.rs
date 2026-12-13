//! Export und Import der Einstellungen als verschlüsselte Datei. Verschlüsselt wird in
//! Kotlin (`SettingsBackup`, AES-256-GCM, Schlüssel aus dem Passwort); hier wird nur der
//! Inhalt zusammengestellt und wieder eingelesen.

use crate::android_bridge as bridge;
use crate::murmel_settings::{self, MurmelSettings};
use serde::{Deserialize, Serialize};
use specta::Type;
use tauri::AppHandle;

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
