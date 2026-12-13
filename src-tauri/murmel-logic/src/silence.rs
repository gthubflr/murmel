//! Automatisches Ende der Aufnahme bei Stille.

/// Wie viele Erkennungs-Frames (`frame_samples` Samples bei `sample_rate` Hz) in
/// `secs` Sekunden passen, aufgerundet. Mindestens 1.
pub fn frames_for_secs(secs: f32, frame_samples: usize, sample_rate: u32) -> usize {
    let frames = (secs.max(0.0) * sample_rate as f32 / frame_samples.max(1) as f32).ceil();
    (frames as usize).max(1)
}

/// Zählt Frames ohne Sprache und meldet genau einmal, wann die Aufnahme enden soll.
pub struct SilenceTimer {
    silence_frames: usize,
    no_speech_frames: usize,
    spoke: bool,
    quiet: usize,
    fired: bool,
}

impl SilenceTimer {
    /// `silence_frames`: so viele stille Frames nach Sprache beenden die Aufnahme.
    /// `no_speech_frames`: so viele stille Frames, wenn noch gar nichts gesagt wurde.
    pub fn new(silence_frames: usize, no_speech_frames: usize) -> Self {
        Self {
            // Mindestens ein stiller Frame, sonst würde schon die Sprache selbst beenden.
            silence_frames: silence_frames.max(1),
            no_speech_frames: no_speech_frames.max(1),
            spoke: false,
            quiet: 0,
            fired: false,
        }
    }

    /// Ein Frame auswerten (`speech` = Sprache erkannt). Liefert `true`, genau einmal,
    /// sobald die Aufnahme enden soll.
    pub fn frame(&mut self, speech: bool) -> bool {
        if speech {
            self.spoke = true;
            self.quiet = 0;
            return false;
        }
        self.quiet += 1;
        let limit = if self.spoke {
            self.silence_frames
        } else {
            self.no_speech_frames
        };
        if !self.fired && self.quiet >= limit {
            self.fired = true;
            return true;
        }
        false
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn feed(timer: &mut SilenceTimer, speech: bool, n: usize) -> Vec<bool> {
        (0..n).map(|_| timer.frame(speech)).collect()
    }

    #[test]
    fn frames_for_secs_rounds_up() {
        // 2,0 s bei 16 kHz und 512 Samples pro Frame: 62,5 -> 63
        assert_eq!(frames_for_secs(2.0, 512, 16_000), 63);
        assert_eq!(frames_for_secs(1.0, 512, 16_000), 32);
    }

    #[test]
    fn frames_for_secs_is_at_least_one() {
        assert_eq!(frames_for_secs(0.0, 512, 16_000), 1);
        assert_eq!(frames_for_secs(-3.0, 512, 16_000), 1);
    }

    #[test]
    fn stops_after_silence_following_speech() {
        let mut t = SilenceTimer::new(5, 100);
        assert!(feed(&mut t, true, 10).iter().all(|fired| !fired));
        let fired = feed(&mut t, false, 5);
        assert_eq!(fired, vec![false, false, false, false, true]);
    }

    #[test]
    fn speech_resets_the_silence_count() {
        let mut t = SilenceTimer::new(5, 100);
        feed(&mut t, true, 3);
        assert!(feed(&mut t, false, 4).iter().all(|f| !f));
        t.frame(true); // wieder Sprache: Zähler beginnt neu
        assert!(feed(&mut t, false, 4).iter().all(|f| !f));
        assert!(t.frame(false));
    }

    #[test]
    fn fires_only_once() {
        let mut t = SilenceTimer::new(3, 100);
        t.frame(true);
        let fired = feed(&mut t, false, 10);
        assert_eq!(fired.iter().filter(|f| **f).count(), 1);
    }

    #[test]
    fn silence_before_any_speech_uses_the_longer_limit() {
        let mut t = SilenceTimer::new(3, 8);
        // Ohne vorherige Sprache enden 3 stille Frames die Aufnahme nicht.
        assert!(feed(&mut t, false, 7).iter().all(|f| !f));
        assert!(t.frame(false), "8. stiller Frame ohne Sprache beendet");
    }

    #[test]
    fn a_limit_of_zero_frames_still_waits_for_speech() {
        // Nie ein Ende nach 0 Frames: mindestens ein stiller Frame nach Sprache.
        let mut t = SilenceTimer::new(0, 0);
        assert!(!t.frame(true));
        assert!(t.frame(false));
    }
}
