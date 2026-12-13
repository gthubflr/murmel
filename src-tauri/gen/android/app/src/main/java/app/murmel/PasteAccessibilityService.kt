package app.murmel

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Fügt diktierten Text in das Eingabefeld ein, das gerade den Fokus hat.
 * Der Dienst liest keine Inhalte aus, er sucht nur das fokussierte Eingabefeld.
 */
class PasteAccessibilityService : AccessibilityService() {

  companion object {
    @Volatile
    var instance: PasteAccessibilityService? = null

    /** Menschenlesbarer Grund des letzten Einfügeversuchs (für Anzeige und Fehlersuche). */
    @Volatile
    var lastDetail: String = ""

    /** Ergebnis von [insert]. */
    const val INSERTED = "inserted"
    const val CLIPBOARD = "clipboard"
    const val PASSWORD = "password"
    const val NO_SERVICE = "no_service"

    /** `method = "ime"` überspringt "Text setzen" und erzwingt die Eingabemethode (nur zum Testen). */
    fun insert(text: String, method: String? = null): String {
      val service = instance
      if (service == null) {
        lastDetail = "Bedienungshilfe nicht verbunden"
        return NO_SERVICE
      }
      return service.insertInto(text, method)
    }

    /** Reine Logik: neuen Feldtext und Cursorposition berechnen. */
    fun spliced(current: String, selStart: Int, selEnd: Int, insert: String): Pair<String, Int> {
      val a = if (selStart >= 0) selStart.coerceAtMost(current.length) else current.length
      val b = if (selEnd >= 0) selEnd.coerceAtMost(current.length) else a
      val from = minOf(a, b)
      val to = maxOf(a, b)
      return Pair(current.substring(0, from) + insert + current.substring(to), from + insert.length)
    }
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
  }

  override fun onUnbind(intent: android.content.Intent?): Boolean {
    instance = null
    return super.onUnbind(intent)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

  override fun onInterrupt() {}

  /** Sucht in einem Fenster-Baum das Eingabefeld mit Fokus. */
  private fun inputFocusIn(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { return it }
    return editableFocused(root, 0)
  }

  private fun editableFocused(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
    if (depth > 40) return null
    if (node.isEditable && node.isFocused) return node
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      editableFocused(child, depth + 1)?.let { return it }
    }
    return null
  }

  /** Aktives Fenster zuerst, danach alle App-Fenster (z. B. Browser mit eigenem Fenster). */
  private fun findField(): AccessibilityNodeInfo? {
    rootInActiveWindow?.let { inputFocusIn(it)?.let { f -> return f } }
    for (window in windows) {
      if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
      val root = window.root ?: continue
      inputFocusIn(root)?.let { return it }
    }
    return null
  }

  private fun insertInto(text: String, method: String?): String {
    val field = findField()
    if (field == null) {
      lastDetail = "Kein Eingabefeld mit Fokus gefunden"
      return toClipboard(text)
    }
    if (field.isPassword) {
      lastDetail = "Passwortfeld: nichts eingefügt"
      return PASSWORD
    }

    // Platzhaltertext ("Suchen …") zählt nicht als Inhalt.
    val current = if (field.isShowingHintText) "" else field.text?.toString() ?: ""
    val (newText, cursor) = spliced(current, field.textSelectionStart, field.textSelectionEnd, text)

    val set = Bundle().apply {
      putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText)
    }
    if (method != "ime" && field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, set)) {
      val sel = Bundle().apply {
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, cursor)
        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, cursor)
      }
      field.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel)
      lastDetail = "Eingefügt"
      return INSERTED
    }

    // Zweiter Versuch: als Eingabemethode "tippen" (ab Android 13). Funktioniert auch,
    // wenn das Feld weder Text setzen noch Einfügen von außen erlaubt.
    if (typeViaInputMethod(field, text)) {
      lastDetail = "Eingefügt (über Eingabemethode)"
      return INSERTED
    }

    // Dritter Versuch: Zwischenablage und Einfügen auslösen.
    copy(text)
    if (field.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
      lastDetail = "Eingefügt (über Einfügen)"
      return INSERTED
    }
    lastDetail = "Die App erlaubt kein Einfügen von außen (${describe(field)})"
    return CLIPBOARD
  }

  /** `true`, wenn der Text per AccessibilityInputConnection eingegeben wurde. */
  private fun typeViaInputMethod(field: AccessibilityNodeInfo, text: String): Boolean {
    val connection = inputMethod?.currentInputConnection ?: return false
    val before = field.text?.toString()
    connection.commitText(text, 1, null)
    // Kurz warten und prüfen, ob der Text angekommen ist. Lässt sich der Feldtext nicht
    // lesen, gilt der Versuch als gelungen (sonst würde der Text doppelt eingefügt).
    Thread.sleep(200)
    field.refresh()
    val after = field.text?.toString() ?: return true
    return after != before || after.contains(text.trim())
  }

  /** Kurzbeschreibung des Felds für die Fehlersuche. */
  private fun describe(field: AccessibilityNodeInfo): String {
    val ids = field.actionList.map { it.id }
    fun has(id: Int) = if (ids.contains(id)) "ja" else "nein"
    return "${field.packageName}, ${field.className}, " +
      "Text setzen: ${has(AccessibilityNodeInfo.ACTION_SET_TEXT)}, " +
      "Einfügen: ${has(AccessibilityNodeInfo.ACTION_PASTE)}, " +
      "Eingabemethode: ${if (inputMethod?.currentInputConnection != null) "ja" else "nein"}"
  }

  /** Meldet die Bedienungshilfe als Eingabemethode für das fokussierte Feld an. */
  override fun onCreateInputMethod(): InputMethod {
    return object : InputMethod(this) {}
  }

  private fun copy(text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Murmel", text))
  }

  private fun toClipboard(text: String): String {
    copy(text)
    return CLIPBOARD
  }
}
