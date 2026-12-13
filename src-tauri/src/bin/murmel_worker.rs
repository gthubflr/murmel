//! Transkriptions-Worker als eigenständiges Programm. Auf Android lässt sich die
//! App selbst nicht als Worker neu starten (`current_exe()` ist `app_process64`),
//! darum wird dieses Programm als `libmurmel_worker.so` mit der APK ausgeliefert.
//! Es spricht dasselbe Protokoll über stdin/stdout wie `handy --transcribe-worker`.

fn main() {
    std::process::exit(handy_app_lib::engine_supervisor::run_worker());
}
