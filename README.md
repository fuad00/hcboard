# iKeyboard

[Download iKeyboard](https://github.com/fuad00/iKeyboard/releases/latest) · [Original project](https://github.com/matasarei/hcboard)

This fork installs alongside hcboard as `net.matasar.keyboard.fold`. Build with
`./gradlew :app:assembleDebug` and enable **iKeyboard** in Android keyboard settings.
The badges, downloads and screenshots in the original guide below refer to upstream hcboard.

**Select all** is next to Paste in the toolbar. It stays available beside word suggestions and uses the current editor’s selection command without reading the clipboard. It is hidden in terminals and during dictation.

**Paste images** from the current Android clipboard by tapping the thumbnail in the toolbar or the highlighted Paste button. The receiving app must support images. The keyboard keeps no clipboard history and hides previews in private fields.

## Offline dictation in English and Russian

A tap on the microphone starts a local session. **Automatic** follows the keyboard layout at that moment. English selects Parakeet Unified English. Russian and other layouts keep the previous GigaAM-Dev default. To dictate English while typing in Russian, choose **English** under **Settings → Voice input → Dictation language**. The choice stays fixed until the recording ends.

### Install a model

1. Open **Settings → Voice input**. Enable the microphone button, select **On-device speech recognition** and open **Manage models**.
2. Download one or both languages through your browser. The APK contains no weights and requests no internet permission. Read the model licence before downloading.

| Language | Model and file | Size | Use |
| --- | --- | ---: | --- |
| English | [Parakeet Unified EN 0.6B Q8_0](https://huggingface.co/handy-computer/parakeet-unified-en-0.6b-gguf/resolve/843b1b175ace04f5a89d379c79e2518c0d065b25/parakeet-unified-en-0.6b-Q8_0.gguf) | 731 MB | Recommended for speed |
| English | [Parakeet Unified EN 0.6B Q5_K_M](https://huggingface.co/handy-computer/parakeet-unified-en-0.6b-gguf/resolve/843b1b175ace04f5a89d379c79e2518c0d065b25/parakeet-unified-en-0.6b-Q5_K_M.gguf) | 541 MB | Smaller English alternative |
| Russian | [GigaAM-Dev v4 Q8_0](https://huggingface.co/alesha-pro/GigaAM-Dev-GGUF/resolve/102584fc3d286fb9bbfdffdec223141fe8000a2f/GigaAM-Dev-Q8_0.gguf) | 255 MB | Russian with English technical terms |

3. Tap **Import** on the matching card, choose the GGUF in Android's file picker and allow microphone access. Keep enough space for the download and the private copy. After SHA-256 verification, the downloaded file can be deleted.
4. **Replace** switches English quantizations or reinstalls the selected model. A failed check leaves the previous copy intact. **Delete** removes only that language. The existing Russian model from 5.5.0 is reused. A missing model opens setup and never triggers cloud transcription.

### Dictate

Tap the microphone and wait for the listening indicator. The bar shows the active language and model. Tap the check mark to stop recording and insert the final text. The toolbar’s Hide keyboard button also finishes transcription before closing. If the editor loses focus, text already shown in the field stays there. Pending audio is never sent to another field. Long stretches without pauses may produce errors near a split.

**Typing during dictation.** In an ordinary empty or unselected text field, type punctuation or words while the red Listening indicator is visible. Continue speaking without restarting the microphone. The spinner shows setup or final transcription. The check mark keeps both speech and manual edits.

**Live dictation** shows drafts in the active app, which may read them before confirmation. Turn it off to send only the confirmed text. Terminals and selected text use a keyboard preview. Password fields and editors opting out of voice input hide the mic. Russian dictation skips steady background noise and omits an automatic final period. It filters standalone Latin “Okay” and “Mm-hmm” from the Russian recognizer, including intentional uses. Cyrillic “окей” and English dictation are unaffected. Say “точка” to request one. The keyboard rechecks ambiguous endings, but a spoken command can still be missed. Internal punctuation, questions and exclamations are preserved. External voice keyboards remain an explicit choice and have their own privacy policies.

### Vocabulary

- **My vocabulary** stores preferred spellings. Add one variant per line. Tap a saved entry to edit or delete it. A distinctive variant like “acme database” is safer than a common word like “base”.
- **Developer vocabulary** enables built-in names including GitHub Actions, Kotlin, Claude Code and PostgreSQL. Personal entries take precedence.
- **Vocabulary help** enables Parakeet's native English contextual biasing. Final recognition can revise earlier words. Exact spelling and alias corrections still work in both languages when biasing is off. GigaAM-Dev uses those corrections without native hotwords.
- **Export** writes personal terms to JSON. **Import** validates the file and asks before replacing the personal list. Use up to 200 entries, 8 aliases per entry, 2–80 characters per spelling and a maximum file size of 512 KiB. Names and aliases must be unique ignoring case.

```json
[
  { "term": "AcmeDB", "aliases": ["acme database", "акми база"] },
  { "term": "Project Atlas" }
]
```

### Credits and licences

Thanks to [Yevhen Matasar](https://github.com/matasarei/hcboard) for hcboard, [Hex](https://github.com/anomalyco/hex) for the vocabulary and streaming reference, [transcribe.cpp](https://github.com/anomalyco/transcribe.cpp/tree/e5570b1e4584eacfb075d245366dc22a940e0f6e) and [Handy Computer](https://huggingface.co/handy-computer/parakeet-unified-en-0.6b-gguf) for the runtime and GGUF conversions. Thanks to [NVIDIA](https://huggingface.co/nvidia/parakeet-unified-en-0.6b) for Parakeet, [ai-sage](https://huggingface.co/ai-sage/GigaAM-v4) for GigaAM and [alesha-pro](https://huggingface.co/alesha-pro/GigaAM-Dev-GGUF) for the developer fine-tune.

iKeyboard uses Apache-2.0. The native runtime and its bundled dependencies carry MIT notices in [NOTICE](NOTICE). The separately downloaded weights have their own terms. Parakeet uses the [NVIDIA Open Model License](https://www.nvidia.com/en-us/agreements/enterprise-software/nvidia-open-model-license/). GigaAM-Dev is published under MIT.

Builds target ARM64 and x86-64 using NDK 28.2.13676358 and CMake 3.31.6. CMake fetches the pinned engine source archive and verifies its hash. See [speech implementation and testing](docs/voice-input.md) for the pin, measurements and limitations.

## Fold layout

- New installations use 90% keyboard height. Adjust it in settings to suit your hands.
- Both displays start with the phone layout. Turn on Developer mode from the gear on a wide display to use the 60% board.
- Tap the globe below the space bar to change languages, or hold it to choose one. Russian and English are enabled on a fresh install. The microphone on the opposite side starts dictation.
- Tap the smiley next to 123 to insert emoji. ABC closes the picker. The Android navigation bar remains separate.
- The normal 123 page puts ₽ on the Russian keyboard and $ on the English keyboard. Both symbol pages centre the question mark between comma and exclamation mark. The second page has $ € £ in columns 7–9.
- A space after a digit, symbol or backspace brings the letters back. Space alone keeps the current symbol page open.
- Bottom padding starts at 0 dp. Enable automatic padding in settings if system controls overlap the keys.
- Turn off the optional number row to use two separate symbol pages. Numeric and password fields keep their dedicated number row.

---

<div align="center">

<img src="docs/assets/logo.svg" alt="" width="96" height="96">

# hcboard

**A keyboard for everyday typing that is ready when you want to tinker — and keeps to itself.**

[![Build](https://github.com/matasarei/hcboard/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/matasarei/hcboard/actions/workflows/build.yml)
[![Latest Release](https://img.shields.io/github/v/release/matasarei/hcboard?label=release&color=blue)](https://github.com/matasarei/hcboard/releases/latest)
[![Download APK](https://img.shields.io/badge/Download-APK-2ea44f?logo=android&logoColor=white)](https://github.com/matasarei/hcboard/releases/latest)
[![Add to Obtainium](https://img.shields.io/badge/Obtainium-Add_to_App-8a2be2?logo=android&logoColor=white)](obtainium://app/https://github.com/matasarei/hcboard)
[![Licence: Apache-2.0](https://img.shields.io/badge/licence-Apache--2.0-green)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84)
[![No network access](https://img.shields.io/badge/network-none-6f42c1)](#privacy)

</div>

## What it is

hcboard is an on-screen keyboard for Android you can use all day: chats, messages, search boxes,
forms. Type or glide across the letters, pick a word from the strip above the keys, and let a tap
of space fix the typo you just made — in any of ten languages, with the phone's own colours,
light or dark.

When you need more than letters, it is already there. Unfold the phone or pick up a tablet and you
get a full 60% layout: Esc, Tab, Caps, Ctrl, Alt, Meta, the symbols printed on the keys and F1–F12
behind Fn. On a phone, Developer mode under the toolbar's gear adds the same keys as a strip above
any layer. Ctrl+C in a terminal is a real Ctrl+C, so an SSH session or Termux behaves like a computer.

And it stays private. The app has no network permission at all, so nothing you type can leave the
phone — there is no analytics, no sync, no account, and nothing is written to a log. Passwords come
from the password manager you already use, and the keyboard never shows or keeps them.

[Read the story behind this project](https://hcnotes.cc/article/articles-the-keyboard-i-always-needed).

## What it looks like

| Fn armed on a foldable | Split in two |
|:---:|:---:|
| <img src="docs/screenshots/fold-fn.jpg" alt="The 60% board under a terminal session on a foldable with Fn armed: the number row shows F1 to F12, the letters show arrows, Home, End, PgUp and PgDn, and the toolbar says Fn · next key" width="360"> | <img src="docs/screenshots/fold-split.jpg" alt="The 60% board split into a left and a right half on a foldable: Esc and 1 to 6 on the left, 7 to Backspace on the right, each half with its own space bar" width="360"> |

- **Fn armed on a foldable:** every key of a 60% board, with the symbols printed where a PC keyboard
  has them. Arm Fn and the keys show what they will type.
- **Split in two:** the same board in two halves, one under each thumb: where a hinge crosses the
  screen, on a phone turned sideways, or always.

| Word suggestions | The gear | Macros, one tap | Building a macro |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/phone-suggestions.jpg" alt="The phone board under the setup screen's try field: after Hello World the toolbar offers World, Worldwide and Worlds" width="170"> | <img src="docs/screenshots/phone-gear-sheet.jpg" alt="The sheet the toolbar's gear opens: a Developer mode switch and a way to Settings" width="170"> | <img src="docs/screenshots/phone-macro-sheet.jpg" alt="The macro sheet over a terminal: the built-in password generator and a macro that types neofetch and presses Enter" width="170"> | <img src="docs/screenshots/phone-macro-editor.jpg" alt="The macro editor with a Type text block and a Press key block for Enter, and a field to try it" width="170"> |

- **Word suggestions:** words to pick while you type: the word as typed, its correction and
  completions.
- **The gear:** Developer mode and Settings, behind one button.
- **Macros, one tap:** play a macro into any field, a terminal included.
- **Building a macro:** snap blocks together, then try the macro right there.

## Everyday typing

- **The iPhone's layout, in Material:** each language's letters sit where the iPhone puts them
  (Russian leaves ъ to a long press on ь; Ukrainian has its apostrophe on the page and ґ on a
  long press on г), the bottom row is ?123, the globe, comma, space, period and return, and
  the symbol pages are the iPhone's 123 and #+=. Two quick spaces after a word type a full stop
  and a space; e-mail and web address fields have `@` or `/` where the comma is.
- **Return to letters on space** in Settings → Feel is on by default. After typing or deleting on
  a symbol page, Space inserts a space and returns to the current alphabet. Space alone leaves
  a fresh page open. Terminals, numbers, phone numbers and date/time fields keep the page open.
- **Glide typing** across the letters of every language, each with its own bundled word list.
- **Word suggestions** while you type: the word as typed, its correction and completions, in the
  toolbar behind a chevron. Space applies the highlighted correction and one backspace takes it
  back, and a word you took back is left alone for the rest of that field. Words with an
  apostrophe are words too, in English, Ukrainian, French and Italian: "whats" becomes "what's",
  "розвязок" becomes "розв'язок", "its" stays and offers "it's", and the apostrophe you typed
  (`'`, `’` or `ʼ`) is the one you get back. A word you tap or glide
  is spaced from the next one as you go on typing, while a following `.` `,` `!` `?` `;` `:` or `)`
  lands right against it ("hello, world", never "hello , world"); no stray space is ever left at
  the end of a field. Both parts can be turned off, and neither runs in password, terminal, number, address
  or e-mail fields. An app that asks for no suggestions gets none, unless you allow that one app
  with Suggest in this app in the gear's sheet.
- **Your own words,** per language (Settings → Suggestions → Custom words): add a word and it is
  suggested, glide-typed and never corrected away; block one and it is never suggested or used as
  a correction.
- **A number row** of 1 to 0 above the letters on a phone, switched on in Settings or the gear's
  sheet; password and number fields always show it. Its #+= key then opens one page of symbols with no
  digits of its own. The 60% board always has its digits.
- **Capitals where a sentence starts,** in fields that ask for them (chat boxes do): the Shift key
  lights up, one tap on it cancels the capital, and terminals, addresses and code get none. It can
  be turned off in Settings.
- **Twenty-one languages:** English, Ukrainian, Russian, Bulgarian, French, Spanish, German, Italian,
  Portuguese, Polish, Dutch, Swedish, Danish, Finnish, Czech, Romanian, Greek, Croatian, Slovenian,
  Lithuanian and Latvian, each with its own layout and long-press accents. English is always on; add
  the others in Settings → Languages → Choose languages. With two or more, a globe key switches
  them: with three or more, a first tap goes back to the language you came from and further taps
  in a row go on through all of them, as on an iPhone, or every tap goes on to the next one, as on
  Gboard (chosen on the Languages screen). Holding it opens the list, and the
  space bar names the one you are typing in; Android's keyboard list and its switcher show the
  same languages. Bulgarian comes on two boards, phonetic (я в е р т) or the
  standard БДС one the iPhone uses (у е и ш щ), picked under Bulgarian in Settings. Portuguese
  spells as in Portugal or in Brazil, picked under Portuguese. For Russian speakers in Bulgaria
  who prefer typing on the Russian ЙЦУКЕН layout, an optional setting enables combined Bulgarian
  vocabulary with collision-safe autocorrect.
  *(Want your language or a feature? [Create an issue](https://github.com/matasarei/hcboard/issues) and tell me!)*
- **Works with TalkBack:** every key is read as what it types now, with the state of Shift and the
  modifiers, and what a long press holds (accents, the cursor trackpad, the language list) is an
  action on the key.
- **The feel of a phone keyboard:** a preview above the key you press, a spring under your finger,
  a light haptic tick, accents on a long press, and a cursor trackpad when you hold the space bar.
- **Your phone's look:** Material 3, with dynamic colour on Android 12 and later. Four themes —
  System, Light, Dark and Black — and the dark board is built on the same background your apps use.
  The highlight (Enter, a locked Shift or Ctrl, the chips) follows your phone's colours, or pick
  red, orange, yellow, green, teal, blue, indigo, purple, pink or a neutral grey from the swatches
  under the theme.
- **A toolbar that stays out of the way:** the gear (Developer mode, the number row and Settings,
  the same sheet on every board, with the phone-only switches dimmed on a wide one), your password
  manager and your macros on the left; the optional microphone for local or external dictation,
  paste and hide on the right. On a phone the left buttons fold behind a › until you tap it, and
  fold again when the keyboard hides (turn on Always show toolbar buttons, in Settings or the
  gear's sheet, to keep them); wide screens always show them. While you type a word, its
  suggestions take the whole strip; the chevron closes them.
- **Your password manager, one tap away.** Logins it offers appear above the keys. The key button
  can also fill a login into the field in front of you, open the manager, or change which one
  Android uses.
- **Fits your hands:** set the keyboard's height and width, a narrowed phone keyboard against
  the left or right edge for one thumb, a width of its own for the wide keyboard, the globe beside
  123 or beside return, the space under the keys (or let it follow the system bar), the haptic
  tick and the key preview in Settings, and try each change in
  the field at the bottom of the screen, or in its password field.

## When you want to tinker

- **A 60% board on wide screens.** Foldables and tablets get every key of a standard 60% layout:
  the letters sit on the ANSI slots of the current language, punctuation that a long alphabet
  displaces stays reachable through Fn, and both Cyrillic layouts fill the top row (ї, ъ). Its
  edges are balanced so the letters sit nearer the middle of the screen, and it can split into a
  left and a right half: by itself where a hinge crosses the screen and on a phone turned sideways,
  or always, or never (Settings → Wide keyboard).
- **A developer strip on phones.** Developer mode, behind the toolbar's gear, puts Esc, Tab, Ctrl,
  Alt, Shift, arrows and Fn above any layer, and the keyboard remembers which apps you use it in.
- **Modifiers that latch the way you expect.** Tap one to arm it for the next key, double-tap or
  long-press to lock it, or hold it and tap another key with a second finger. They survive layer
  switches, and the toolbar says what is armed. Every key shows what it will type as Shift or Fn
  changes it.
- **Terminals get real key events.** Ctrl+C is a signal, not a copy; in ordinary text fields
  Ctrl+A/C/V/X are select, copy, paste and cut.
- **Positional shortcuts.** Ctrl+С on a Cyrillic board is Ctrl+C, as on a PC, and while a modifier
  is armed the keys show the Latin letters they will send.
- **Macros built from blocks.** Snap together coloured blocks — type text (tick Secret to hide it),
  press a key such as Esc, F1 or Shift, a combination like Ctrl+Shift+T, random keys, repeat, wait,
  paste, copy the field to the clipboard — then play the macro into any field from the toolbar's
  macro button (Settings → Macros). The editor has a field
  to try a macro in before you use it. One comes built in: a password generator that types 16
  random letters, digits and symbols.
- **Backup to one file** (Settings → Backup): export your settings, custom words and macros to a
  file you save where you like, and import it on this phone or another. Import replaces all three,
  after asking.

## Privacy

- **No `INTERNET` permission.** It is not in the manifest, so the app cannot reach the network even
  if it tried. No analytics, no crash reporting, no account, no sync.
- **Nothing you type is logged or stored.** Word lists ship inside the app; suggestions look only
  at the word before the cursor, on the phone, and not at all in a password or terminal field.
  The only words kept are the ones you add or block yourself in Custom words; like the settings,
  they stay on the phone and are part of Android's own backup of the app when that is on.
- **Autofill suggestions belong to your manager.** When it offers a login above the keys, those
  chips are views your manager draws; the keyboard places them and never reads them.
- **A login the keyboard types for you is held for one moment only.** "Fill a login" opens a small
  screen that your password manager fills. That screen blocks screenshots, shows nothing, and hands
  the login to the app you came from, within 30 seconds, once: started from a username field, the
  username goes there and the password into that app's next password field, within 10 seconds;
  started from a password field or a terminal, only the password goes in. Then it is overwritten in
  memory. It is never written down, logged, or put into an Android message between apps.
- **A generated password is typed, not kept.** The password generator's keys are made fresh on
  each run and go straight into the field as key presses; they are not stored, logged or shown by
  the keyboard, and word suggestions do not read them back.
- **Macros are saved like your settings.** They stay on the phone, and like the settings they are
  part of Android's own backup of the app when you have backup turned on. A text marked Secret is
  hidden on screen and saved encrypted, with a key kept in the phone's own keystore that never
  leaves it: a backup carries only the encrypted form, so after restoring onto another phone you
  type the secret again. Any other text is saved as you wrote it. The password generator makes new
  passwords each time and saves none.
- **Copying a field is your macro's doing, and never a password field's.** A Copy field block puts
  the field's text on the clipboard when the macro plays it, and does nothing in a password field.
  When the macro also types a secret or random keys, the copy is marked sensitive, so Android
  hides it in its clipboard preview.
- **A backup file goes only where you save it.** Export uses Android's own file picker; the
  keyboard still has no network access. The file is readable JSON, except the secret texts in your
  macros: those are encrypted with a passphrase you choose when you export (PBKDF2 and AES-GCM),
  which is not stored anywhere, so without it they cannot be restored. A secret this phone can no
  longer open (restored from Android's backup onto another phone) is exported empty.
- **Everything is on the phone**, which is also why there is nothing to sign in to.

## Install

### Option 1: Official Release (Recommended)
Download the latest signed release APK (`hcboard-vX.Y.Z.apk`) directly from [GitHub Releases](https://github.com/matasarei/hcboard/releases/latest).

> **Note for direct APK installs:** Because this is an independent open-source release with a newly created developer certificate, Android or Samsung Auto Blocker may show an *"Unrecognized app"* or *"Unknown developer"* prompt. Tap **More details › Install anyway**. The app requests zero network permissions and cannot transmit any data.

### Option 2: Automatic Updates via Obtainium
To receive automatic background update notifications without an app store:
1. Install [Obtainium](https://github.com/ImranR98/Obtainium) on your Android device.
2. Tap the **[Add to Obtainium](obtainium://app/https://github.com/matasarei/hcboard)** button (or tap **Add App** in Obtainium and paste `https://github.com/matasarei/hcboard`).
3. Tap **Add** to install and track updates.

### Option 3: Development Builds
Every push to `main` produces an automated debug build in the [dev pre-release](https://github.com/matasarei/hcboard/releases/tag/dev) (`hcboard-dev.apk`).

---

### Setup on your phone
After installing the APK, open **hcboard** from your app launcher. The setup screen guides you to:
1. Enable **hcboard** in your on-screen keyboards list.
2. Select **hcboard** as your active input method.
3. Tap **Open settings** to customise themes, height, and languages.

Or with adb:
```
adb install -r hcboard-release.apk
```

## Build

Requires JDK 17 and the Android SDK (platform 37).

```
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
scripts/enable-ime.sh            # installs the debug APK and makes it the current keyboard
```

The instrumented smoke test needs an emulator or device: `./gradlew :app:connectedDebugAndroidTest`.

## Third-party code and data

hcboard is licensed under the [Apache License 2.0](LICENSE). It includes code and data from other
projects, under Apache-2.0 and, for the Ukrainian word list, CC BY 4.0; the exact attributions are
in [NOTICE](NOTICE), and the app shows them, with the libraries it is built on and their licences,
under Settings → About → Open-source licences.

| What | From | Licence |
|---|---|---|
| Glide-typing classifier (`input/glide/GlideClassifier.kt`) | [FlorisBoard](https://github.com/florisboard/florisboard), `StatisticalGlideTypingClassifier.kt` by The FlorisBoard Contributors, after Étienne Desticourt's analysis for AnySoftKeyboard | Apache-2.0 |
| Word lists for Russian, Bulgarian, French, Spanish, German, Italian, Brazilian Portuguese and Polish (`assets/dictionaries/`) | [Android Open Source Project](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/), the `*_wordlist.combined` files, filtered by `scripts/build-wordlist.py` and merged with this project's everyday-word overlays (`scripts/wordlists/<language>-everyday.tsv`) | Apache-2.0 |
| Word lists for Dutch, Swedish, Danish, Finnish, Czech, Romanian, Greek, Croatian, Slovenian, Lithuanian, Latvian and European Portuguese (`assets/dictionaries/`) | [Android Open Source Project](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/), the `*_wordlist.combined` files, filtered by `scripts/build-wordlist.py` | Apache-2.0 |
| English word list (`assets/dictionaries/en_US.txt`) | [Android Open Source Project](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/), filtered by `scripts/build-wordlist.py` and merged with this project's modern-word overlay (`scripts/wordlists/en-modern.tsv`) | Apache-2.0 |
| Ukrainian word list (`assets/dictionaries/uk.txt`) | [Helium314/aosp-dictionaries](https://codeberg.org/Helium314/aosp-dictionaries), `wordlists_experimental/main_uk.combined`, built from the [Leipzig Corpora Collection](https://wortschatz.uni-leipzig.de/en/download/) word lists, merged with this project's everyday-word overlay (`scripts/wordlists/uk-everyday.tsv`) | CC BY 4.0 (overlay Apache-2.0) |
| UI toolkit and libraries | [AndroidX](https://developer.android.com/jetpack/androidx) and Jetpack Compose, Material 3 | Apache-2.0 |
| Language | [Kotlin](https://kotlinlang.org/) | Apache-2.0 |

Design references, not code: the layout follows Gboard's proportions and the feel follows the
iPhone keyboard; nothing from either was copied.

## Contributing

Want your language or a feature? [Create an issue](https://github.com/matasarei/hcboard/issues) and tell me!

`CLAUDE.md` holds the build commands and the conventions that matter in this codebase. Work lands
through pull requests to `main`; every pull request runs the unit tests and lint.
