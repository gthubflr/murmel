package app.murmel

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.view.accessibility.AccessibilityNodeInfo
import app.tauri.plugin.JSObject

/**
 * Timer löschen, pausieren und fortsetzen durch Bedienen der Uhr-App über die
 * Bedienungshilfe: Die Timer-Seite wird geöffnet und der passende Knopf angetippt, wie es
 * ein Mensch täte. Nötig, weil Uhr-Apps diese Aufträge über die offizielle Schnittstelle
 * nicht annehmen. Abhängig von der Beschriftung der Knöpfe in der Uhr-App.
 */
object ClockAutomation {
  private const val GOOGLE_CLOCK = "com.google.android.deskclock"

  private fun ok(message: String? = null) = JSObject().put("ok", true).also {
    if (message != null) it.put("message", message)
  }

  private fun fail(message: String) = JSObject().put("ok", false).put("message", message)

  /** Wörter in der Beschriftung (Text oder Bedienungshilfe-Beschreibung) pro Aktion. */
  private fun labels(action: String): List<String> = when (action) {
    "delete", "deleteAll" -> listOf("lösch", "delete", "entfern", "remove")
    "pause" -> listOf("pause", "pausier", "anhalten")
    else -> listOf("fortsetz", "weiter", "resume", "start", "play", "abspiel")
  }

  fun timer(context: Context, action: String): JSObject {
    val service = PasteAccessibilityService.instance
      ?: return fail("Die Bedienungshilfe ist aus")
    val pkg = CommandActions.clockPackage.ifEmpty {
      if (isInstalled(context, GOOGLE_CLOCK)) GOOGLE_CLOCK else ""
    }
    val intent = Intent(AlarmClock.ACTION_SHOW_TIMERS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (pkg.isNotEmpty()) intent.setPackage(pkg)
    try {
      context.startActivity(intent)
    } catch (e: Exception) {
      return fail("Uhr-App lässt sich nicht öffnen")
    }

    val words = labels(action)
    var clicked = 0
    val repeat = if (action == "deleteAll") 12 else 1
    for (round in 0 until repeat) {
      val found = waitForButton(service, pkg, words, 5000)
      if (found == null) {
        if (clicked > 0) break
        return fail("Knopf nicht gefunden (gesehen: ${seen(service)})")
      }
      if (!click(found)) {
        if (clicked > 0) break
        return fail("Knopf lässt sich nicht antippen")
      }
      clicked++
      Thread.sleep(700)
    }
    // Zurück in die vorherige App.
    Thread.sleep(300)
    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    return ok()
  }

  private fun isInstalled(context: Context, pkg: String): Boolean =
    runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

  /** Wartet, bis die Uhr-App vorne ist und einen passenden Knopf zeigt. */
  private fun waitForButton(
    service: AccessibilityService, pkg: String, words: List<String>, timeoutMs: Long
  ): AccessibilityNodeInfo? {
    val end = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < end) {
      val root = service.rootInActiveWindow
      if (root != null && (pkg.isEmpty() || root.packageName == pkg)) {
        findButton(root, words)?.let { return it }
      }
      Thread.sleep(300)
    }
    return null
  }

  private fun label(node: AccessibilityNodeInfo): String =
    listOfNotNull(node.contentDescription, node.text).joinToString(" ").lowercase()

  /** Erster antippbarer Knopf (von oben nach unten, links nach rechts), dessen Beschriftung passt. */
  private fun findButton(root: AccessibilityNodeInfo, words: List<String>): AccessibilityNodeInfo? {
    var best: AccessibilityNodeInfo? = null
    fun walk(node: AccessibilityNodeInfo) {
      val text = label(node)
      if (text.isNotEmpty() && words.any { text.contains(it) }) {
        val target = clickableSelfOrParent(node)
        if (target != null && best == null) best = target
      }
      for (i in 0 until node.childCount) node.getChild(i)?.let { walk(it) }
    }
    walk(root)
    return best
  }

  private fun clickableSelfOrParent(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    var current: AccessibilityNodeInfo? = node
    var depth = 0
    while (current != null && depth < 4) {
      if (current.isClickable) return current
      current = current.parent
      depth++
    }
    return null
  }

  private fun click(node: AccessibilityNodeInfo): Boolean =
    node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

  /** Beschriftungen auf dem Bildschirm, für die Fehlermeldung (hilft beim Nachbessern). */
  private fun seen(service: AccessibilityService): String {
    val root = service.rootInActiveWindow ?: return "nichts"
    val labels = linkedSetOf<String>()
    fun walk(node: AccessibilityNodeInfo) {
      val text = listOfNotNull(node.contentDescription, node.text).joinToString(" ").trim()
      if (text.isNotEmpty() && node.isClickable) labels.add(text.take(24))
      for (i in 0 until node.childCount) node.getChild(i)?.let { walk(it) }
    }
    walk(root)
    return labels.take(10).joinToString(" | ").ifEmpty { "keine Knöpfe" }
  }
}
