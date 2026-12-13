//! Android: kein Tastatur-/Maus-Simulator. Dieselbe Schnittstelle wie `input.rs`,
//! damit `clipboard.rs` kompiliert. Eingefügt wird auf Android über die
//! Bedienungshilfe (Kotlin-Plugin), nie über simulierte Tastendrücke.

use std::sync::Mutex;
use tauri::AppHandle;

const NOT_ON_ANDROID: &str = "Tastendruck-Simulation gibt es auf Android nicht";

pub struct Enigo;

#[derive(Clone, Copy, Debug)]
pub enum Key {
    Return,
    Control,
    Meta,
    Shift,
    Other(u32),
    Unicode(char),
}

#[derive(Clone, Copy, Debug)]
pub enum Direction {
    Press,
    Release,
    Click,
}

pub trait Keyboard {
    fn key(&mut self, key: Key, direction: Direction) -> Result<(), String>;
}

impl Keyboard for Enigo {
    fn key(&mut self, _key: Key, _direction: Direction) -> Result<(), String> {
        Err(NOT_ON_ANDROID.to_string())
    }
}

pub struct EnigoState(pub Mutex<Enigo>);

impl EnigoState {
    pub fn new() -> Result<Self, String> {
        Err(NOT_ON_ANDROID.to_string())
    }
}

pub fn get_cursor_position(_app_handle: &AppHandle) -> Option<(i32, i32)> {
    None
}

pub fn send_paste_ctrl_v(_enigo: &mut Enigo, _hold_ms: u64) -> Result<(), String> {
    Err(NOT_ON_ANDROID.to_string())
}

pub fn send_paste_ctrl_shift_v(_enigo: &mut Enigo, _hold_ms: u64) -> Result<(), String> {
    Err(NOT_ON_ANDROID.to_string())
}

pub fn send_paste_shift_insert(_enigo: &mut Enigo, _hold_ms: u64) -> Result<(), String> {
    Err(NOT_ON_ANDROID.to_string())
}

pub fn paste_text_direct(_enigo: &mut Enigo, _text: &str) -> Result<(), String> {
    Err(NOT_ON_ANDROID.to_string())
}
