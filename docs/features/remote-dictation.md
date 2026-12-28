# Dictate from a phone

Remote dictation is a Labs opt-in, off by default, audience Everyone, group
Dictation. The fork's Android APK exposes Remote dictation under Labs,
off by default. Contract:
[remote-dictation.md](../remote-dictation.md); design/status:
[Android plan](../plans/android-remote-dictation.md).

```ts
Labs › Remote dictation                       // remote.enable
├─ Off (default) -> no tailnet socket or Tailscale probing
└─ On -> Remote dictation joins the sidebar
   ├─ no Tailscale IPv4 -> state explains why; retries every 5 s
   ├─ listening -> address and paired device list
   ├─ Pair device / hex remote pair             // remote.pair
   │  └─ five-minute one-use QR/payload -> POST /pair -> device token
   ├─ Remove… / hex remote revoke <id>          // remote.revoke
   │  └─ persist revoked token -> cancel remote work -> refuse future auth
   ├─ phone WAV -> existing transcription service -> returned text
   └─ phone stream -> existing stream owner -> dictation yields first

Android Labs › Remote dictation
├─ Sign in to Tailscale on both devices -> scan the PC QR inside Hex or paste its payload
├─ Open a hex-remote://pair link -> review the PC address and confirm pairing
├─ Reorder paired PCs -> first compatible reachable PC gets the recording
├─ Speak into the Hex keyboard -> remote partials preview, final inserts once
├─ PC can't finish -> retry the same in-memory audio on the next PC or this phone
│  └─ the note under the text says why: Tailscale off, PC not reachable, unpaired, no model
├─ Hex menu › Transcribe on -> PC · connected / not connected / checking…, or Phone
│  ├─ the PC, with what it answers right now and the model it holds
│  ├─ PC model for <language> -> PC's choice, one of its installed models, or This phone
│  └─ This phone -> use the installed or bundled phone model
└─ PC holds another model or language -> POST /selection, wait up to 20 s, then stream
```

The phone names its dictation language, and the model chosen for it if any, when
it opens a stream. A Windows PC that holds something else switches to it as if
it had been picked there: `POST /selection?language=xx[&model=id]` answers at
once, the app loads the model, and the phone keeps recording and sends the
audio once the stream opens. `GET /selection` lists the held selection and the
installed models with their languages; only installed models can be chosen,
and nothing downloads. Without a chosen model the PC uses its
Switch-with-keyboard model for the language, else the held model if it knows
the language, else its first installed model that does. macOS and Linux hosts
answer `switchable: false` and keep their own selection.

The phone keeps its link to the preferred PC current by itself
([RemoteLink](../../android/app/src/main/java/ly/anoma/hex/speech/RemoteLink.kt)).
It asks the PC whenever Hex is used (the keyboard or the floating button
appears, a dictation starts, the menu opens) and at every change of the
phone's network, which is how Tailscale going off and coming back shows; a PC
that doesn't answer is asked again after 1, 2, 4 and 8 s. A dictation that
finds no PC keeps trying every 0.7 s while it records, for at least its first
3 s, and a stream opened late gets the recording from its start; after that
the phone transcribes it. The PC's listener looks for its Tailscale address
every 5 s and binds again when it returns.

**Labs → Floating dictation** is a separate Android opt-in. It asks for
Accessibility, Display over other apps, and Microphone. Over a visible Android
keyboard and an editable non-password field, Hex offers a floating voice
button. Tap it to open the waveform, cancel, and insert controls. The
service records by itself, so the keyboard stays open; where Android refuses
it the microphone, it records through a small activity as before, which
hides the keyboard. The
flow uses the same remote order and phone fallback as the Hex keyboard.
It cancels when the editor changes and checks the original field before
inserting. If the editor refuses insertion, the overlay can offer a manual
copy for one minute. [Android service](../../android/app/src/main/java/ly/anoma/hex/floating/FloatingDictationService.kt).

The Android client streams 16 kHz mono PCM in 200 ms chunks, uses a one-minute
recording cap, and retains the capture in memory for fallback. It runs the
phone's translation feature locally. PC credentials are encrypted by Android
Keystore. The experimental APK uses a separate package so it can be installed
alongside upstream Hex. In-app account sign-in and device discovery are
pending. Phone-to-PC inference needs verification on a physical device.

On Windows, [copy the Android pairing link](../../scripts/copy-android-pairing-link.ps1)
from PowerShell with `.\scripts\copy-android-pairing-link.ps1`. The link contains a
single-use grant that expires in five minutes. If a phone app does not open
custom links, paste it into Hex Remote or scan the desktop QR there.

Settings are `remote_dictation.enabled`, `.port` (47821 by default), and
`.process_transcripts` (off). Each has a release `hex settings` key. The
listener is app-owned on Windows, Linux and macOS; service helpers do not
start it. Windows looks for an active Tailscale adapter before falling back
to the Tailscale CLI. It binds only a validated Tailscale IPv4, never the local API port
or a wildcard, and refuses peers outside the tailnet IP ranges. An exact
allowlist excludes app control, microphone capture, meetings and model
preparation. Only authenticated health/capabilities, the selection routes,
whole WAV clips and the existing stream routes are exposed, plus code-gated
pairing.

Phone results stay out of History and Paste Last and are never pasted by
the PC. Optional processing reuses Global mode and its privacy choices;
the remote switch is separate from Process API transcripts. Whole clips
retain the service's existing long-clip/model-copy fallback; streams retain
its single shared admission, lease, bounds and dictation priority.

Sources: [remote listener](../../src/local_api/remote.rs),
[device store](../../src/local_api/remote/devices.rs),
[pane](../../src/rune_ui/remote.rs),
[settings](../../src/app_settings/remote.rs),
[Labs](../../src/labs.rs). Tests beside the listener and store cover
remote.enable/pair/revoke, peer/bind refusal, route isolation, limits and
rate limiting; local API tests cover the reused handlers. The
`remote-dictation` scene is a fixture, not native proof. Linux goldens are
pending; no real phone, firewall, QR scanner or speech engine was exercised
for this feature. New translations await native-speaker review.

Windows firewall provisioning is manual and scoped as the contract
explains; Hex never adds a broad exception or elevates. A sleeping PC stays
unreachable. HTTPS and remote History remain undecided. See the plan for
Android work and real-device acceptance checks.


Observed on Windows (2026-11-15): local build and strict Clippy passed;
remote/API/Labs/i18n filters passed (15/54/66/25 tests); settings had 136
passes and the three known Russian-locale failures. All three remote scenes
and Windows Labs were rendered and inspected in light and dark. The
renderer emitted LLVM legalization diagnostics while still producing the
inspected PNGs. These are fixture checks, not tailnet or native interaction
proof. The existing Rune pin is retained after a dev-head update required
an unavailable published dependency feature; see the plan's verification
record. No GitHub Actions were used.
