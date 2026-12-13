// Liste der Sprachbefehle für den Info-Reiter. Gleicher Inhalt wie BEFEHLE.md.

export interface CommandHelp {
  group: string;
  say: string[]; // Beispiele, wie man es sagt
  what: string; // was passiert
}

export const COMMANDS: CommandHelp[] = [
  {
    group: "Apps",
    say: ["öffne Aimp", "starte die App Blue Mail", "Kamera öffnen"],
    what: "Öffnet die App. Der Name darf ungefähr stimmen.",
  },
  {
    group: "Apps",
    say: ["App schließen", "Aimp schließen", "schließe die App"],
    what: "Zeigt die Startseite, aber nur wenn die App im Vordergrund ist. Sonst passiert nichts.",
  },
  {
    group: "Navigation",
    say: ["zur Startseite", "Startbildschirm"],
    what: "Zeigt die Startseite.",
  },
  { group: "Navigation", say: ["zurück"], what: "Zurück-Taste." },
  {
    group: "Navigation",
    say: ["Bildschirm sperren"],
    what: "Sperrt das Handy.",
  },
  {
    group: "Navigation",
    say: ["Screenshot", "mach einen Screenshot"],
    what: "Macht ein Bildschirmfoto.",
  },
  {
    group: "Taschenlampe",
    say: ["Taschenlampe an", "Taschenlampe aus", "Taschenlampe"],
    what: "Schaltet die Taschenlampe ein, aus oder um.",
  },
  {
    group: "Musik",
    say: ["spiele Musik", "Musik abspielen"],
    what: "Wiedergabe starten (Medientaste).",
  },
  {
    group: "Musik",
    say: ["Pause", "Musik stopp"],
    what: "Wiedergabe anhalten.",
  },
  {
    group: "Musik",
    say: ["nächstes Lied", "vorheriges Lied", "Lied zurück"],
    what: "Zum nächsten oder vorherigen Titel.",
  },
  {
    group: "Lautstärke",
    say: ["lauter", "leiser", "Lautstärke erhöhen", "Lautstärke runter"],
    what: "Medienlautstärke um eine Stufe ändern.",
  },
  {
    group: "Timer und Wecker",
    say: ["Timer auf fünf Minuten", "Timer 30 Sekunden", "Timer eine Stunde"],
    what: "Stellt einen Timer.",
  },
  {
    group: "Timer und Wecker",
    say: ["Timer stoppen", "Timer löschen"],
    what: "Öffnet die Uhr-App und tippt selbst auf Pause bzw. Löschen (der erste Timer in der Liste). Dauert ein bis zwei Sekunden.",
  },
  {
    group: "Timer und Wecker",
    say: ["Timer pausieren", "Timer fortsetzen", "alle Timer löschen"],
    what: "Pausiert, setzt fort oder löscht alle Timer, ebenfalls durch Bedienen der Uhr-App.",
  },
  {
    group: "Timer und Wecker",
    say: ["Wecker auf sieben Uhr dreißig", "Wecker auf 7:30", "Wecker auf halb acht"],
    what: "Stellt einen Wecker.",
  },
  {
    group: "Timer und Wecker",
    say: ["Wecker aus", "Wecker löschen"],
    what: "Stoppt oder löscht den nächsten Wecker. Das hängt von der Uhr-App ab.",
  },
  {
    group: "Timer und Wecker",
    say: ["Wecker am Mittwoch um sieben Uhr", "Wecker auf Montag 6 Uhr 15"],
    what: "Stellt einen Wecker für einen Wochentag.",
  },
  {
    group: "Timer und Wecker",
    say: ["Wann klingelt der nächste Wecker"],
    what: "Zeigt (und liest bei Sprachausgabe vor), wann der nächste Wecker klingelt.",
  },
  {
    group: "Timer und Wecker",
    say: ["Welche Wecker habe ich", "zeige meine Wecker"],
    what: "Öffnet die Weckerliste der Uhr-App. Android gibt nur den nächsten Wecker heraus, nicht alle.",
  },
  {
    group: "Lichter",
    say: ["Flur an", "schalte Kellerlicht aus", "Wohnzimmer Lampe an", "alle Lichter aus"],
    what: "Schaltet Shelly-Lichter aus der Liste in den Einstellungen. Trifft ein Wort mehrere Lichter (z. B. „Keller“), gehen alle an oder aus. Nur im Heim-WLAN.",
  },
  {
    group: "Web",
    say: ["öffne URL www.golem.de in Firefox", "öffne golem punkt de"],
    what: "Öffnet die Webseite im genannten Browser, sonst im Standardbrowser. Die Adresse muss eine Endung wie .de oder .com haben.",
  },
  {
    group: "System",
    say: ["Handy ausschalten", "schalte das Smartphone aus", "Handy neu starten"],
    what: "Öffnet nur das Ausschaltmenü. Du tippst selbst.",
  },
  {
    group: "System",
    say: ["Einstellungen öffnen", "WLAN-Einstellungen", "Bluetooth-Einstellungen"],
    what: "Öffnet die Einstellungsseite. Ein- oder Ausschalten tippst du selbst.",
  },
  {
    group: "Mehrere Befehle",
    say: ["öffne Aimp und spiele Musik", "lauter und dann nächstes Lied"],
    what: "Bis zu drei Befehle, verbunden mit „und“ oder „dann“.",
  },
];
