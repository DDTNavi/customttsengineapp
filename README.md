# DDT Navi Voice (customttsengineapp)

An offline text-to-speech engine for Android, used by [DDT Navi](https://github.com/DDTNavi/navi) for
turn-by-turn voice guidance in English, Chinese and Japanese on phones whose own speech engine does
not speak them. It is a normal Android speech engine (`TextToSpeechService`), so any app can use it
and it appears under Settings > Text-to-speech.

- Package: `hu.ddt.navi.voice` (DDT Navi picks the engine by this name)
- ABI: `arm64-v8a` only
- Speech: [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx), pinned in `gradle/libs.versions.toml`
- Voices: not in the APK. They are downloaded once, over HTTPS, from the DDT Navi server and are
  checked by size and SHA-256 before use; after that nothing needs a connection.

## Licences

This program is licensed under the **GNU General Public License, version 3 or later** (see
`LICENSE`), because the Sherpa-ONNX library it ships statically contains eSpeak NG (GPL-3.0-or-later).
That is why it is a separate app and not part of DDT Navi: DDT Navi only asks Android to install it,
and talks to it through the system speech API.

| Part | Licence |
|---|---|
| This app | GPL-3.0-or-later |
| Sherpa-ONNX (k2-fsa) | Apache-2.0 (contains eSpeak NG, GPL-3.0-or-later) |
| ONNX Runtime | MIT |
| Voice: Kokoro (English, Chinese) | Apache-2.0 (training data credits: Koniwa, SIWIS, CC BY) |
| Voice: Supertonic 3 (Japanese) | OpenRAIL-M (use restrictions apply; shown before download) |

The voice models are separate downloads with their own licences, listed on the app's screen with a
link. Models under non-commercial licences are never offered; the app refuses any manifest entry
whose licence is not on its allow list (`ModelManifest.ALLOWED_LICENCES`).

You are free to get, study, change and share the source code of this app under the GPL. The source
of the exact build you hold is this repository at the tag of its version.

## Voice manifest

On opening its screen the app reads `GET https://ddtnavi.nux.hu/v1/voice-models`:

```json
{"models":[{
  "id": "kokoro-en-zh-v1",
  "kind": "kokoro",
  "languages": ["en", "zh"],
  "sids": {"en": 0, "zh": 3},
  "lang": "",
  "licence": "Apache-2.0",
  "licenceUrl": "https://www.apache.org/licenses/LICENSE-2.0",
  "files": [{"name": "model.onnx", "bytes": 123, "sha256": "<64 hex>"}]
}]}
```

Each file is fetched from `<manifest URL>/<id>/<name>` with `Range` resume. Names are flat; a data
folder is published as one `.zip` marked `"unzip": true`, which the app unpacks after checking its
hash (an entry that would leave the model folder is refused). `kind` is `kokoro` (files `model.onnx`,
`voices.bin`, `tokens.txt`, `lexicon-*.txt`, `*-zh.fst`, `espeak-ng-data.zip`, `dict.zip`) or
`supertonic` (`duration_predictor.onnx`, `text_encoder.onnx`, `vector_estimator.onnx`,
`vocoder.onnx`, `tts.json`, `unicode_indexer.bin`, `voice.bin`; the language is sent with each
request). An entry that is malformed or off the allow list is dropped.

The server publishes these files (DDTNavi/navi, `server/deploy/publish-voices.sh`, run by the owner).
Until they are published the app shows "No voices are listed yet" and every language answers "not
supported", so callers fall back to another engine.

## Build

Needs JDK 17 and the Android SDK 34.

```bash
bash tools/throwaway-key.sh                      # makes a git-ignored throwaway signing key
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Every build from this repository is a **debug build signed with a throwaway key** and is for
testing only. Nothing here publishes an APK. A release is built and signed by the owner on the
machine that holds the real key, then published from DDT Navi's server tooling.

The workflow `.github/workflows/build.yml` runs only when started by hand (`workflow_dispatch`);
its action versions are pinned to exact releases.

## Not yet verified

There is no device in the build environment. The JVM tests cover the manifest, the resumable
checksummed download, the PCM conversion and language mapping. Loading a real model and speaking
through the system API has to be checked on a phone.
