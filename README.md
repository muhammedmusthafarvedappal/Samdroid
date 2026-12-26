# SAM (retro) for Android

SAM, the Software Automatic Mouth of 1982, as an Android text to speech engine, made from
Muhammed Musthafa's own NVDA add-on (samTTS 1.0.0). The engine is the add-on's engine, ported to
Java line by line, so the phone sounds like the add-on.

## What is in here

    AndroidManifest.xml        the app, its screen and the text to speech engine service
    src/com/musthafa/samtts/sam/   the engine, ported from the add-on's Python
        Tables.java            every table, generated from the add-on's own table modules
        Reciter.java           text to the phoneme string (the add-on's two rule sets)
        Parser.java            phoneme string to phonemes with lengths and stress
        Renderer.java          phonemes to 22050 Hz, 8-bit unsigned samples
        Text.java              numbers as words, and cutting a passage into pieces
        Sam.java               the six voices and the whole chain in one call
    src/com/musthafa/samtts/   the Android side
        TtsService.java        the text to speech engine Android talks to
        MainActivity.java      type something and speak it, the voices, the five sliders
        SettingsActivity.java  the same, as the engine's own settings screen
        Prefs.java             the voice and the sliders, kept, and the add-on's mapping
        Speaker.java           plays the samples
        AboutActivity.java     what this app is, and one list of his details
        Ui.java                the look: colours, one button shape, one type and spacing scale
    res/                       the theme, the engine's settings link, the launcher icon

## The engine is the add-on's engine

The port was checked against the add-on's own Python, not by ear: for eight phrases and eight
voices (the six presets plus both ends of every slider) the Java engine produces the same phoneme
string and byte for byte the same samples as the add-on, 64 of 64 combinations identical. The
piece splitter that cuts a long passage into speakable pieces matches the add-on's too.

The add-on ships no CMU dictionary file, so every word takes the reciter's rule path. The port
does the same, which is why the phone sounds like the add-on and not like a dictionary.

## Building

    ./build.sh

Needs JDK 17, Android build-tools (aapt2, d8, zipalign) and android.jar from a platform. Point it
at them with ANDROID_SDK, BT_DIR and PLATFORM_JAR if they are not in the usual places. The output
is `build/SAM-retro-1.0-unsigned-aligned.apk`, unsigned: sign it with your own key.

    apksigner sign --ks mykey.jks --out SAM-retro.apk build/SAM-retro-1.0-unsigned-aligned.apk

## The About screen

One page: what this app is, how to choose it in Android's text to speech settings, and then
the developer's details as one list - his name, his email, his GitHub page and his Telegram.
No other screens hang off it.

## Using it as the phone's voice

1. Install the app.
2. Settings, Accessibility, Text to speech output, choose "SAM (retro)".
3. The gear beside it opens the voice and the five sliders.

## TalkBack

Every control is a real control with its own name, one to a row. The sliders are named and speak
their own values. No control carries a content description for words it already shows, and nothing
on the screen is said twice.

Telegram: https://t.me/nvda11blindsexp11
