//! Android: keine globalen Tastenkürzel (Ersatz für `tauri_impl.rs`).

use tauri::AppHandle;

use crate::settings::ShortcutBinding;

pub fn init_shortcuts(_app: &AppHandle) {}

pub fn validate_shortcut(_raw: &str) -> Result<(), String> {
    Ok(())
}

pub fn register_shortcut(_app: &AppHandle, _binding: ShortcutBinding) -> Result<(), String> {
    Ok(())
}

pub fn unregister_shortcut(_app: &AppHandle, _binding: ShortcutBinding) -> Result<(), String> {
    Ok(())
}
