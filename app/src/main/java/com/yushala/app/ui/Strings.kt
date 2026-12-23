package com.yushala.app.ui

/**
 * Lightweight runtime localization for English, Hindi (हिन्दी), and French (Français).
 */
data class LocalizedLabels(
    val session: String,
    val fx: String,
    val mic: String,
    val global: String,
    val tabla: String,
    val melody: String,
    val tanpura1: String,
    val tanpura2: String,
    val trills: String,
    val manjeera: String,
    val prefs: String,
    val cloudMenu: String,
    val settingsMenu: String,
    val tunerMenu: String,
    val aboutMenu: String,
    val aboutTitle: String,
    val aboutBody: String,
    val close: String
)

fun labelsFor(language: String): LocalizedLabels = when (language) {
    "हिन्दी" -> LocalizedLabels(
        session = "सत्र",
        fx = "इफेक्ट्स",
        mic = "माइक",
        global = "ग्लोबल",
        tabla = "तबला",
        melody = "हारमोनियम",
        tanpura1 = "तानपुरा 1",
        tanpura2 = "तानपुरा 2",
        trills = "स्वरमंडल",
        manjeera = "मंजीरा",
        prefs = "सेटिंग्स",
        cloudMenu = "क्लाउड सिंक, बैकअप व रिकॉर्डिंग",
        settingsMenu = "सेटिंग्स / प्राथमिकताएं",
        tunerMenu = "पिच मीटर / ट्यूनर",
        aboutMenu = "युशाला के बारे में",
        aboutTitle = "युशाला के बारे में",
        aboutBody = "युशाला v1.0 — निःशुल्क, ओपन-सोर्स भारतीय शास्त्रीय संगीत रियाज़ ऐप। 112 राग, 61 ताल, तानपुरा 1 व 2, तबला, हारमोनियम, स्वरमंडल, वाइब्राफोन, मंजीरा, FX, लाइव पिच ट्यूनर, माइक+मिक्स WAV रिकॉर्डिंग, MIDI इनपुट और वैकल्पिक क्लाउड सिंक।",
        close = "बंद करें"
    )
    "Français" -> LocalizedLabels(
        session = "SESSION",
        fx = "EFFETS",
        mic = "MICRO",
        global = "Global",
        tabla = "Tabla",
        melody = "Mélodie",
        tanpura1 = "Tanpura 1",
        tanpura2 = "Tanpura 2",
        trills = "Swarmandal",
        manjeera = "Manjeera",
        prefs = "Réglages",
        cloudMenu = "Cloud, Sauvegarde & Enregistrements",
        settingsMenu = "Paramètres / Préférences",
        tunerMenu = "Accordeur / Hauteur",
        aboutMenu = "À propos de Yushala",
        aboutTitle = "À propos de Yushala",
        aboutBody = "Yushala v1.0 — Studio gratuit et open-source de musique classique indienne. 112 ragas, 61 taals, Tanpura 1 & 2, Tabla, Harmonium, Swarmandal, Vibraphone, Manjeera, FX, accordeur en direct, enregistrement WAV, MIDI et synchronisation Cloud optionnelle.",
        close = "Fermer"
    )
    else -> LocalizedLabels(
        session = "SESSION",
        fx = "FX",
        mic = "MIC",
        global = "Global",
        tabla = "Tabla",
        melody = "Melody",
        tanpura1 = "Tanpura 1",
        tanpura2 = "Tanpura 2",
        trills = "Trills",
        manjeera = "Manjeera",
        prefs = "Prefs",
        cloudMenu = "Cloud Sync, Backup & Recordings",
        settingsMenu = "Settings / Preferences",
        tunerMenu = "Pitch Meter / Tuner",
        aboutMenu = "About Yushala",
        aboutTitle = "About Yushala",
        aboutBody = "Yushala v1.0 — Free, open-source Indian classical riyaz studio for Android. 112 ragas, 61 taals, Tanpura 1 & 2, Tabla, Harmonium/Lehra, Swarmandal, Vibraphone, Manjeera, FX (EQ/Reverb/Compressor/ADSR), live Pitch Tuner, mic-mixed WAV recording, USB/BT MIDI input, and optional cloud sync.",
        close = "CLOSE"
    )
}
