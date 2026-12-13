//! Android: keine globalen Tastenkürzel. Ersatz mit gleicher Schnittstelle wie
//! `handy_keys.rs`; Auslösen läuft über den schwebenden Knopf (Kotlin-Plugin).

use tauri::AppHandle;

use crate::settings::ShortcutBinding;

/// Platzhalter, damit `try_state::<HandyKeysState>()` kompiliert.
pub struct HandyKeysState;

pub fn validate_shortcut(_raw: &str) -> Result<(), String> {
    Ok(())
}

pub fn init_shortcuts(_app: &AppHandle) -> Result<(), String> {
    Err("Tastenkürzel gibt es auf Android nicht".into())
}

pub fn register_shortcut(_app: &AppHandle, _binding: ShortcutBinding) -> Result<(), String> {
    Ok(())
}

pub fn unregister_shortcut(_app: &AppHandle, _binding: ShortcutBinding) -> Result<(), String> {
    Ok(())
}

#[tauri::command]
#[specta::specta]
pub fn start_handy_keys_recording(_app: AppHandle, _binding_id: String) -> Result<(), String> {
    Err("Tastenkürzel gibt es auf Android nicht".into())
}

#[tauri::command]
#[specta::specta]
pub fn stop_handy_keys_recording(_app: AppHandle) -> Result<(), String> {
    Ok(())
}
