# Spielstand

Web-App zum Aufschreiben der Punkte bei Kartenspielen – fürs Handy gemacht, funktioniert offline und lässt sich auf dem Homescreen installieren.

## Ablauf
1. **Neues Spiel** → Spiel auswählen (aktuell: Skyjo, Rage, Rommé, Flip 7)
2. **Spieler hinzufügen** (bekannte Namen werden vorgeschlagen, Reihenfolge änderbar)
3. **Pro Runde Punkte eintragen** – Tabelle, Summen und Platzierung werden automatisch berechnet

## Skyjo
- Das Spiel endet, sobald jemand am Ende einer Runde ≥ 100 Punkte hat (einstellbar); die niedrigste Summe gewinnt.
- **Verdopplung** (abschaltbar): Wer die Runde beendet hat und nicht allein die wenigsten Punkte hat, bekommt seine (positiven) Punkte doppelt.
- Negative Werte über die ±-Taste eingeben.
- Runden lassen sich nachträglich durch Antippen bearbeiten oder löschen.

## Rage
- 10 Runden, in Runde 1 gibt es 10 Karten, danach jeweils eine weniger (Rundenzahl einstellbar).
- Pro Runde je Person **Ansage**, **Stiche** und **Bonus** eintragen.
- Wertung: 1 Punkt pro Stich, **+10** bei genau getroffener Ansage, sonst **−5** (beides einstellbar). Unter „Bonus“ kommen die Punkte aus Bonus-Rage- (+5) und Mad-Rage-Karten (−5).
- Passt die Summe der Stiche nicht zur Kartenzahl, fragt die App nach. Die höchste Summe gewinnt.

## Rommé
- Wer zuerst alle Karten abgelegt hat, wird als **Raus** markiert und bekommt 0 Punkte.
- Alle anderen tragen den Wert ihrer Restkarten als Minuspunkte ein (Joker 20, Ass 11, Bube/Dame/König 10, sonst Augenzahl).
- **Hand-Rommé** (abschaltbar): Legt jemand alle Karten auf einmal ab, zählen die Restkarten der anderen doppelt.
- Das Spiel endet, sobald jemand ≥ 500 Minuspunkte hat (einstellbar); die niedrigste Summe gewinnt.

## Flip 7
- Pro Runde je Person die Summe der **Zahlen** und der **Plus**-Karten (+2 bis +10) eintragen, dazu bei Bedarf **×2** und **Flip 7** antippen. Wer eine Zahl doppelt hatte, lässt die Felder leer (0 Punkte).
- Wertung: Zahlen (mit ×2 verdoppelt) + Plus-Karten + **15** bei Flip 7 (einstellbar).
- Das Spiel endet, sobald jemand am Ende einer Runde ≥ 200 Punkte hat (einstellbar); die höchste Summe gewinnt. Bei Gleichstand an der Spitze geht es weiter, bis jemand allein vorne liegt.

## Starten
Kein Build nötig – einfach statisch ausliefern, z. B.:

```sh
python3 -m http.server 8000
```

und `http://localhost:8000` öffnen. Für GitHub Pages reicht es, den Branch als Quelle einzustellen.

Daten werden lokal im Browser (localStorage) gespeichert.

## Direkt mit einem Spiel starten
`index.html?spiel=romme` öffnet sofort den Zettel für Rommé (ebenso `rage`, `skyjo`, `flip7`). Ohne bekanntes Spiel fragt die App beim ersten Start „Was spielt ihr?“ und schlägt das gewählte Spiel danach immer vor.

## Android-App
In `android/` liegt die App „Spielzettel“ für Google Play: Einwilligung, Werbebanner oben, darunter genau diese Web-App. Sie wird bei jedem Build fest eingebaut und läuft offline.

```sh
cd android
./gradlew assembleDebug    # Test-App mit Googles Test-Werbung
./gradlew bundleRelease -PadmobAppId=ca-app-pub-…~… -PadmobBannerId=ca-app-pub-…/…
```

**Ein Store-Eintrag pro Spiel:** In der Play Console je Spiel einen benutzerdefinierten Store-Eintrag mit dem Parameter `romme`, `rage` usw. anlegen und so verlinken:

```
https://play.google.com/store/apps/details?id=de.flinkeldein.spielzettel&listing=romme&referrer=spiel%3Dromme
```

`listing` wählt den Store-Eintrag, `referrer` verrät der App nach der Installation das Spiel. Wer den Eintrag über die Play-Suche findet, bringt keinen `referrer` mit und bekommt die Frage „Was spielt ihr?“.

## Weitere Spiele hinzufügen
Neue Spiele werden in `js/games.js` im Objekt `GAMES` registriert (Name, Spielerzahl, Einstellungen, Eingabefelder pro Runde `fields`, `scoreRound`, `isFinished`). Die Kommentare oben in der Datei beschreiben alle Optionen.
