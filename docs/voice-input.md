# Speech recognition in iKeyboard 5.6.0

## Engine selection

The previous [handy-computer revision](https://github.com/handy-computer/transcribe.cpp/blob/fcdf11ce393741db1bf7a84c9d3b6d74c6684866/src/arch/parakeet/model.cpp#L3716) supports Parakeet Unified buffered streaming. Its streaming path ignores vocabulary. [Hex at f47283d](https://github.com/anomalyco/hex/tree/f47283dcc869b3728979908fc72fcc7e31383cf7) pins a patched engine in Cargo.toml. This build pins [the same source at e5570b1](https://github.com/anomalyco/transcribe.cpp/tree/e5570b1e4584eacfb075d245366dc22a940e0f6e). The CMake archive SHA-256 is bf3057dfcc8f30fb6a65037429923876ac93822a171c4ad92f56b2a7b1fd0b96. The MIT texts for transcribe.cpp, ggml, miniz and Silero VAD match the existing notices.

| Area | Hex reference | iKeyboard |
| --- | --- | --- |
| Streaming | [Capture](https://github.com/anomalyco/hex/blob/f47283dcc869b3728979908fc72fcc7e31383cf7/src/dictation.rs) resamples to 16 kHz and feeds fresh samples in blocks of at least 2,560. Stream tuning selects model-specific context sizes. | Android records mono 16 kHz PCM. English sends 160 ms blocks through the native stream API with 1,600 ms left context, 800 ms chunks and 320 ms lookahead. First display requires context plus processing time. |
| Terms | [Vocabulary](https://github.com/anomalyco/hex/blob/f47283dcc869b3728979908fc72fcc7e31383cf7/src/dictation/vocabulary.rs) combines preferred spellings and sounds-like variants. Labs controls the bias strength. Some modes can use screen terms. | Only explicit personal and built-in terms are used. No screen sampling, external rewrite or cloud service. |
| Recognition | [GGUF session](https://github.com/anomalyco/hex/blob/f47283dcc869b3728979908fc72fcc7e31383cf7/src/transcription/gguf_session.rs) selects prompt, terms or native bias by capability. [Parakeet extension](https://github.com/anomalyco/transcribe.cpp/blob/e5570b1e4584eacfb075d245366dc22a940e0f6e/include/transcribe/parakeet.h) supports RNN-T tree scoring offline and acoustic rescoring for streams. | Vocabulary help supplies 1.5 nats per piece and indexed aliases at stream start. Finalization can correct provisional words. GigaAM uses overlapping previews within each offline window. Both models apply bounded, exact spelling corrections. |
| Files and memory | [Catalog](https://github.com/anomalyco/hex/blob/f47283dcc869b3728979908fc72fcc7e31383cf7/src/transcription/artifacts.rs) pins filenames, bytes and checksums. The engine can keep a warm model or release it on idle. | External browser and Android document picker. Verified private copy, single-model mutex, one native session per dictation. Close the decoder before freeing weights even after cancellation. A running native call may take time to return. |

The immutable request captures the layout, manual override, preview and vocabulary switches. No language detection runs on the audio. The active editor owns the composing span. Terminal fields and selections use a separate preview. Password and no-microphone checks are shared with the original IME.

English finalizes on a pause after 12 seconds or at 60 seconds to bound native history. The same model immediately serves the next block. Russian uses the original 4–10 second windows and 750 ms preview cadence. Neither boundary ends the recording. The text draft grows with the transcript. Speech near a hard boundary can be split, and a very slow device can fall behind capture.

## File verification

The importer enforces the size limit and hashes a temporary file before replacing the private copy. A cached verification is invalidated by a change of size or modification time. The model management screen verifies again on entry. [SpeechModels.kt](../app/src/main/kotlin/net/matasar/keyboard/ime/SpeechModels.kt) contains pinned download URLs.

| File | Bytes | SHA-256 |
| --- | ---: | --- |
| GigaAM-Dev-Q8_0.gguf | 255076352 | 058bf20a7e3ad2184b25178aa4ec00fcaf6f7622d4563641521d0e98f6b7448b |
| parakeet-unified-en-0.6b-Q8_0.gguf | 731357568 | 4b50b6dd862bf6e346929aaf4f5eaacec003bfa3f56462d6c874b41ef2f38795 |
| parakeet-unified-en-0.6b-Q5_K_M.gguf | 540795264 | f9def6f9b4e83ab7d006df3e1b676dfa1f973a3b6da232a9c99fcaa66bcd2836 |

## Test notes

Single-run smoke measurements on an ARM64 Android emulator using the debug JNI library in an isolated test process. Times include model opening and processing pre-recorded synthetic audio as fast as possible. Peak memory is process VmHWM, including mapped weights and runtime overhead. These are not physical phone latency or accuracy estimates.

| Model | Audio duration | Processing time | Peak RSS | RSS after close |
| --- | ---: | ---: | ---: | ---: |
| Parakeet Q8_0 | 8.58 s | 3.19 s | 1,173 MiB | 123 MiB |
| Parakeet Q5_K_M | 8.58 s | 4.70 s | 990 MiB | 74 MiB |
| GigaAM-Dev Q8_0 | 3.35 s | 0.49 s | 388 MiB | 128 MiB |

Both English quantizations returned FastAPI, Kubernetes, GitHub Actions, PostgreSQL, Redis, Docker, PyTorch, NVIDIA and CUDA on the same sample with vocabulary enabled. The mixed Russian sample retained Claude Code and GitHub Actions. One clip cannot determine comparative word error rate. Q8_0 matches the SHA-256 in the Hex catalog and was faster here. Q5_K_M saved about 184 MiB of peak RSS.

The emulator also ran a separate test build with synthetic PCM substituted for the microphone. Checks covered an upgrade from 5.5.0, missing models, importing both languages via the file picker, live English across multiple windows, switching to Russian, manual English on a Russian layout, confirmation-only input, and personal JSON import and export. The normal APK uses AudioRecord and includes no fixtures.

JVM tests cover settings defaults, model routing, invalid files including matching length with bad SHA-256, exact matching, dictionary edits, JSON limits and 124 seconds of sequential English samples. Run the following from the project root.

```sh
./gradlew :app:testDebugUnitTest :app:checkDependencyLicences :app:lintDebug :app:assembleDebug
```

### Physical ARM64 Fold smoke test

Installed the debug APK over 5.5.0 and verified both private model checksums. A separate Android test process loaded the ARM64 library extracted from the APK and processed the same synthetic samples. English Q8_0 took 3.07 seconds for 8.58 seconds of audio and peaked at 1,179 MiB RSS. Russian Q8_0 took 0.24 seconds for 3.35 seconds of audio and peaked at 393 MiB RSS. RSS after close was about 131 and 130 MiB respectively. Both outputs preserved the technical names listed above. These measurements include model opening and exclude microphone capture, editor rendering and typing latency.

Remaining checks include physical microphone performance, x86-64 runtime, background thermal pressure, third-party editors with unusual composition handling and accuracy on a varied human speech corpus.
