package app.murmel

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Rückmeldung auf einen Befehl: Blase am Knopf (immer), dazu je nach Einstellung
 * Quittungston, Sprachausgabe mit der Android-Systemstimme und Vibration.
 */
object Feedback {
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var ttsFailed = false

  private class Pending(val text: String, val rate: Float, val pitch: Float, val kind: String)

  private var pending: Pending? = null

  /** Kurze Sätze für die Sprachausgabe. Die Blase zeigt den ausführlichen Text. */
  private val confirmations = listOf(
    "Befehl ausgeführt", "Verstanden", "Wird ausgeführt", "Erledigt",
    "Bestätigt", "Ausführung abgeschlossen", "Befehl bestätigt", "Programm ausgeführt"
  )
  private val repeats = listOf(
    "Bitte wiederholen", "Befehl nicht erkannt", "Eingabe unklar, bitte wiederholen",
    "Bitte noch einmal"
  )
  private var lastPhrase = ""

  /** Eine Antwort aus der Liste, nie zweimal dieselbe hintereinander. */
  private fun pick(list: List<String>): String {
    val choice = list.filter { it != lastPhrase }.random()
    lastPhrase = choice
    return choice
  }

  private fun spoken(kind: String) = when (kind) {
    "ok" -> pick(confirmations)
    "repeat" -> pick(repeats)
    else -> "Das geht nicht"
  }

  fun show(
    context: Context, kind: String, text: String, mode: String,
    vibrate: Boolean, rate: Float, pitch: Float
  ) {
    // "info": Antwort mit eigenem Text (z. B. nächster Wecker), wird bei Sprachausgabe vorgelesen.
    val base = if (kind == "info") "ok" else kind
    OverlayService.showBubble(text, base)
    if (vibrate) vibrate(context, base)
    when (mode) {
      "tones" -> Chirps.play(base)
      "voice" -> speak(
        context.applicationContext,
        // Bei Fehlern wird der Grund gesprochen (ohne den Klammerzusatz "(gehört: …)").
        Pending(
          when (kind) {
            "info" -> text
            "fail" -> text.substringBefore(" (").ifBlank { spoken(kind) }
            else -> spoken(kind)
          },
          rate, pitch, base
        )
      )
    }
  }

  private fun vibrate(context: Context, kind: String) {
    val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31) {
      (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
    // verstanden: 1x kurz, wiederholen: 2x kurz, nicht ausführbar: 1x lang
    val pattern = when (kind) {
      "ok" -> longArrayOf(0, 60)
      "repeat" -> longArrayOf(0, 60, 90, 60)
      else -> longArrayOf(0, 450)
    }
    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
  }

  private fun speak(context: Context, item: Pending) {
    if (ttsFailed) {
      Chirps.play(item.kind)
      return
    }
    val engine = tts
    if (engine == null) {
      pending = item
      tts = TextToSpeech(context) { status ->
        if (status == TextToSpeech.SUCCESS && prepare(context)) {
          ttsReady = true
          pending?.let { say(context, it) }
        } else {
          ttsFailed = true
          pending?.let { Chirps.play(it.kind) }
        }
        pending = null
      }
      return
    }
    if (ttsReady) say(context, item) else pending = item
  }

  /** Deutsche Stimme, die offline arbeitet. `false`, wenn es keine gibt. */
  private fun prepare(context: Context): Boolean {
    val engine = tts ?: return false
    val available = engine.setLanguage(Locale.GERMANY)
    if (available == TextToSpeech.LANG_MISSING_DATA || available == TextToSpeech.LANG_NOT_SUPPORTED) {
      return false
    }
    val offline = engine.voices?.filter {
      it.locale.language == "de" && !it.isNetworkConnectionRequired
    }
    if (offline.isNullOrEmpty()) return false
    // Die gewählte Standardstimme behalten, wenn sie offline geht; sonst die erste Offline-Stimme.
    val current = engine.voice
    if (current == null || current.isNetworkConnectionRequired || current.locale.language != "de") {
      engine.voice = offline.first()
    }
    return true
  }

  private fun say(context: Context, item: Pending) {
    val engine = tts ?: return
    engine.setSpeechRate(item.rate)
    engine.setPitch(item.pitch)
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val attributes = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
      .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
      .build()
    // Laufende Musik wird nur kurz leiser.
    val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
      .setAudioAttributes(attributes)
      .build()
    audio.requestAudioFocus(focus)
    engine.setAudioAttributes(attributes)
    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
      override fun onStart(utteranceId: String?) {}
      override fun onDone(utteranceId: String?) { audio.abandonAudioFocusRequest(focus) }
      @Deprecated("Deprecated in Java")
      override fun onError(utteranceId: String?) { audio.abandonAudioFocusRequest(focus) }
    })
    engine.speak(item.text, TextToSpeech.QUEUE_FLUSH, null, "murmel-feedback")
  }
}
