package app.murmel

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.sin

/**
 * Kurze Quittungstöne im Stil von Raumschiff-Computern, selbst als Sinuswellen erzeugt
 * (keine Aufnahmen):
 *  - ok:     schneller, aufsteigender Doppelton
 *  - repeat: drei Töne, der letzte fällt ab (wie eine Rückfrage)
 *  - fail:   tiefer, absteigender Doppelton
 */
object Chirps {
  private const val SAMPLE_RATE = 22050
  private const val VOLUME = 0.38

  /** Ein Ton mit gleitender Frequenz von [from] nach [to] Hertz. */
  private fun glide(from: Double, to: Double, ms: Int): DoubleArray {
    val n = SAMPLE_RATE * ms / 1000
    val out = DoubleArray(n)
    var phase = 0.0
    val fade = minOf(n / 3, SAMPLE_RATE * 12 / 1000)
    for (i in 0 until n) {
      val t = i.toDouble() / n
      // Sanfter Verlauf der Tonhöhe, leichtes Vibrato für den "Computer"-Klang.
      val freq = (from + (to - from) * t) * (1.0 + 0.012 * sin(2 * PI * 7 * t))
      phase += 2 * PI * freq / SAMPLE_RATE
      val envelope = when {
        i < fade -> sin(PI / 2 * i / fade)
        i > n - fade -> sin(PI / 2 * (n - i) / fade)
        else -> 1.0
      }
      // Grundton plus ein leiser Oberton: heller, "elektronischer".
      out[i] = (sin(phase) + 0.28 * sin(2 * phase)) / 1.28 * envelope
    }
    return out
  }

  private fun silence(ms: Int) = DoubleArray(SAMPLE_RATE * ms / 1000)

  private fun samples(kind: String): DoubleArray = when (kind) {
    "ok" -> glide(820.0, 1500.0, 60) + silence(14) + glide(1250.0, 2100.0, 95)
    "repeat" -> glide(720.0, 960.0, 70) + silence(20) +
      glide(960.0, 1240.0, 70) + silence(20) + glide(1240.0, 900.0, 130)
    else -> glide(470.0, 340.0, 150) + silence(30) + glide(340.0, 215.0, 240)
  }

  /** Spielt den Ton `kind` ab. Läuft in einem eigenen Thread und blockiert nicht. */
  fun play(kind: String) {
    Thread {
      val pcm = samples(kind)
      val data = ShortArray(pcm.size) { (pcm[it] * VOLUME * Short.MAX_VALUE).toInt().toShort() }
      val track = AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(data.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()
      track.write(data, 0, data.size)
      track.play()
      // Nach dem Abspielen freigeben.
      Handler(Looper.getMainLooper()).postDelayed({ track.release() }, pcm.size * 1000L / SAMPLE_RATE + 200)
    }.start()
  }
}
