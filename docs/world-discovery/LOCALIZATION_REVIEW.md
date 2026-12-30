# Localisation: what is done and what needs a native speaker

Everything below was written for this work without a native-speaker review. The tests prove that
every string exists in all 27 languages and that every vocabulary is registered and parses; they
cannot prove the words are what a person of that language would say.

## 1. Search vocabularies

One file per language in `android/app/src/main/kotlin/app/roadstr/core/discovery/lexicon/`
(`LexiconXx.kt`). The English vocabulary is merged behind every other one, so English words are
understood in every language.

| Tier | Languages | What the vocabulary covers |
|---|---|---|
| Full | en, it, de, fr, es, pt, nl | 52–53 categories, 14–15 attributes, 18 cuisines, the "near me / in / near / near my destination / along the route / open now" phrases and filler words |
| Core | bg, cs, da, el, et, fi, ga, hr, hu, ja, lt, lv, mt, pl, ro, ru, sk, sl, sv, zh | 18–19 categories (restaurant, fast food, café, bar, pub, supermarket, convenience store, pharmacy, fuel, charging station, parking, hotel, hospital, ATM, bank, post office, police, cinema, train station), 4 attributes (vegan, vegetarian, gluten-free, open 24 hours), one cuisine line, and the same phrases |

A search for a category a core language does not list (for example "bakery" or "airport") is not
understood in that language unless the English word is typed; the ordinary search then runs, so
nothing breaks, it just is not interpreted.

The words for Bitcoin and Lightning are the same everywhere and live once in `LexiconPayments.kt`,
together with each language's words for "accepts" and "pay with". Commands, stops, arrival, days and
everyday needs are in `LexiconRequests.kt` (seven full languages) and `LexiconRequestsCore.kt` (the other
twenty); the words around hours and distances are in `QuantityReader.kt`. None had a native review. To add a way of saying something, put the
request in `android/app/src/test/resources/discovery/requests.tsv` first, then the missing building block.

### Priorities for a native review

1. **Scripts without spaces or with their own tokenisation:** ja, zh (particles such as の / 的, no word boundaries), then el, bg, ru. They use the project's own Unicode normaliser (D-04); the parser tests cover a handful of phrases each.
2. **Languages that inflect the place name:** fi, hu, et, lv, lt, pl, cs, sk, sl, hr, ru. "Near Helsinki" is "Helsingin lähellä": the vocabulary matches stems and prefixes, and the town is then looked up as typed. A reviewer should add the common case endings of "in / near" phrases.
3. **The rarest:** ga, mt.
4. **Everything else in the core tier**, then the full-tier languages (their vocabularies are larger and so are the chances of a missing everyday word).

### How to review

- Read the file; each line is `kind NAME: word, word, …`. Kinds are documented in `Lexicon.kt`.
- To add a category to a core language, copy the line of that category from `LexiconEn.kt`, translate the words, keep the name before the colon.
- Run `./gradlew :app:testDebugUnitTest --tests '*Lexicon*' --tests '*NaturalQueryParser*'` in `android/` and `flutter test test/native_world_discovery_contract_test.dart`.
- Add the phrases you checked to `NaturalQueryParserTest` so the review is kept.

## 2. Interface strings

76 strings (each in 27 languages) were added by this work, all through the generator
`tools/kotlin_rewrite/generate_android_nostr_strings.dart`:

| Group | Count | Where it shows |
|---|---|---|
| `native_websearch_*` | 37 | Settings → Search → Web results in search, the web part of the search list, problems |
| `native_browser_*` | 18 | The in-app browser (optional variant) |
| `native_search_web_*` | 8 | The offer, question and results of the web part of the search |
| `native_search_notice_*` | 6 | The one-line notes under a place search |
| `native_history_*` | 4 | The route history |
| `native_settings_web_results*` | 2 | The row in Settings |
| `native_map_whats_here` | 1 | The long-press menu |

Things a reviewer should check in particular: the privacy sentences (`native_websearch_privacy`,
`native_websearch_google`, `native_websearch_link_note`) say exactly what is sent and to whom; "SearXNG instance"
is translated as "instance" in most languages and left as the product name where a translation would
confuse; informal versus formal address ("tu"/"vous", "du"/"Sie") follows the existing app strings
where they exist and the informal form elsewhere.

### Startup screens (2026-10-06)

Six strings per language, written for the update from the Flutter app and kept in
`tools/kotlin_rewrite/native_recovery_translations.dart` (the Flutter ARB files have no such screen);
`generate_android_onboarding_strings.dart` writes them into `native_onboarding_strings.xml`.

| String | Where it shows |
|---|---|
| `native_onboarding_recovery_title` / `_body` | The protected storage could not be opened (before, these two were English in every language) |
| `native_onboarding_migration_failed_title` / `_body` | The old app's data could not be brought over: nothing was erased or changed, the old data stays on the phone |
| `native_onboarding_migration_retry` / `_skip` | "Try again" and "Continue without importing" |

Confidence, in the same order as the vocabularies: the full-tier languages (it, de, fr, es, pt, nl) and
sv, da, fi, pl, cs, sk, sl, hr, hu, ro, bg, el, ru, ja, zh are plain sentences of the kind the app already uses and are
likely fine; et, lv, lt carry the inflection risk; **ga and mt are the least reliable** and most want a native
speaker's eye. Register follows the app's existing strings of each language (checked against `searchHint` and `noRouteFound` in the ARB files): informal in it, es, da, sv, fi, pl, ro, ga and mt; formal in de (Sie), nl (u), fr, pt, cs, sk, sl, hr, hu, et, bg, el, lv, lt, ru and zh (您); polite form in ja.

### Home, settings and onboarding strings (2026-10-07)

These live in the app's own ARB files, so the Flutter app and the Kotlin app both read them.

- **28 keys were missing from 25 languages** (everything but en and it): the greeting and the quick actions of the
  home screen, the speedometer styles, the movement-cursor styles, "keep the screen on outside navigation" and the
  minimum brightness. They showed in English. Each now has a translation.
- **Onboarding text that was English in 18 languages** (bg, cs, da, el, et, fi, ga, hr, hu, ja, lt, lv, mt, ro, sk, sl,
  sv, zh): fifteen strings each, from the welcome line to the "ready" line, so the first screens a new person sees are
  in their language. The permission instructions (`onboardingGrapheneBody`) were English in seven more (de, es, fr, nl,
  pl, pt, ru) and are translated too. The Android settings path in them uses the wording of each language's Android.
- Two wrong words fixed on the way: Italian "Tachigrafo" (a tachograph) is now "Tachimetro", and Maltese
  "Postijiet miftuħin" ("open places") for the saved places is now "Postijiet salvati".
- What is still the same as English is meant to be: product and protocol names (OSRM, Lightning, CCS, CHAdeMO, nsec1…),
  units written the same way (`{m} min`) and words that are the same in that language ("Menu", "Hotel", "Sport",
  "Analog" in da/de/sv).

Register follows the existing strings of each language: formal in de, nl, bg, cs, el, hr, lt, lv, sk, sl, fr, ru;
informal in the others. Confidence is as for the vocabularies above: the sentences are short and plain, **ga and mt are
the least reliable** (for ga the word for "foreground" in the permission text and the greetings; for mt the greetings and
"predefinit") and most want a native speaker's eye; et, lv and lt carry the inflection risk. The labels that must stay
short (speedometer and cursor styles) were kept to one or two words.

### Voice search (2026-10-18)

Twenty-one strings for the offline speech recogniser — the Settings card (what it is, its states, the download, delete and
the four problems), the privacy sentence, and the listening card — in all 27 languages. They live in
`tools/kotlin_rewrite/native_speech_translations.json`; `generate_android_speech_strings.dart` writes
`native_speech_strings.xml` for each language and `test/native_speech_strings_test.dart` fails if a language lacks a key,
loses the `%1$d` of the model size, leaves a sentence in English, or if a resource file differs from the catalogue. The
licence line (`native_speech_attribution`) is English everywhere on purpose.

Vocabulary follows what each language already uses for the navigation voice: "download" is `Stáhnout`, `Herunterladen`,
`Télécharger`, `Baixar` (Brazilian Portuguese, as in the rest of the app), `Pobierz`, and so on; "model" is the local word
for it. Where the app addresses the user it keeps the language's existing register (formal in de, nl, fr, pt, cs, sk, sl,
hr, hu, et, bg, el, lv, lt, ru, zh; informal in it, es, da, sv, pl, ro, ga, mt; polite in ja). Finnish uses impersonal
sentences, because the app's Finnish is formal and a formal imperative reads stiffly. Slavic first-person sentences ("I did
not hear anything") use impersonal wording (`Nic nebylo slyšet`, `Ничего не слышно`, `Nic nie słychać`) to avoid
guessing the user's grammatical gender.

Confidence: de, fr, es, it, pt, nl, sv, da, pl, cs, sk, sl, hr, hu, ro, bg, el, ru, ja, zh, fi are plain sentences of the
kind the app already uses and are likely fine; et, lv, lt carry the inflection risk; **ga and mt are the least reliable**
and most want a native speaker's eye (in mt, `diskors` was chosen for "speech" and `rikonoxximent` for "recognition").
Things a reviewer should check in particular: the privacy sentence says that the model comes from `huggingface.co`, that
it sees the IP address and the download, and that nothing said leaves the phone.

## 3. Known gaps, stated plainly

- No language was reviewed by a native speaker.
- Core-tier languages understand about a third of the categories.
- Right-to-left languages are not among the 27, so no right-to-left layout was needed or tested.
- The numbers and dates in the results use the device formats; opening hours are shown as the map data has them.
