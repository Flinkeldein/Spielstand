# Room kommt transitiv über WorkManager aus den Play-Bibliotheken und lädt seine Klassen per
# Reflection. Ohne diese Zeile stürzt der Release-Build beim Start ab (siehe Bilder-Sudoku).
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Methoden, die die Spielzettel aus JavaScript aufrufen
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
