# LUNA · Voice Skin

Talking to your home is cool. Talking to your starship is even cooler. 🖖

**LUNA gives Kiosk Satellite a voice display inspired by Star Trek.** Your question appears in blue, the answer in orange. The radar responds to the conversation. You can use it with any dashboard.

<p align="center"><a href="https://iluminanti.github.io/luna-voice-skin-public/preview/"><img src="assets/voice-skin.png" width="640" alt="LUNA showing a simulated question and answer about the atelier temperature"></a></p>

**[Try the silent demo](https://iluminanti.github.io/luna-voice-skin-public/preview/)** · [Latest release](https://github.com/Iluminanti/luna-voice-skin-public/releases/latest) · [How it works](#how-it-works)

## What is LUNA?

A full-screen or docked skin for **Android 7.0+** and **Kiosk Satellite 2026.11.14+**. Kiosk Satellite handles voice recognition and playback through your configured assistant. LUNA displays the conversation without storing it or making network requests.

### Radar and telemetry

In full screen, blue pulses travel inward as LUNA listens. The rings change pattern during processing, then orange pulses travel outward as the assistant replies. With **Reactive** enabled, the radar also responds to audio levels.

The **COM LINK** panel shows six readings for each conversation.

- **RX PEAK** and **TX PEAK** show the highest relative audio levels for your voice and the reply.
- **RX TIME** and **TX TIME** show how long the assistant spent listening and responding.
- **LINK TIME** shows the total elapsed time. **PROCESS** shows how long the assistant spent processing your request.

## Installation

### Community Plugins (Recommended)

Use the button below to open LUNA Voice Skin in Kiosk Satellite. Review the plugin before choosing **Trust and install**.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=Iluminanti/luna-voice-skin-public)

Or search for `LUNA Voice Skin` in **Settings > Plugin Manager > Browse plugins**. LUNA is listed in [Community Plugins](https://kiosksatellite.com/plugins/).

### Manual

1. Open **Settings > Plugin Manager** in Kiosk Satellite and turn on **Enable Plugins**.
2. Choose **Add plugin**, paste `https://github.com/Iluminanti/luna-voice-skin-public` and choose **Preview**.
3. Review the plugin and choose **Trust and install**.

### Choose the skin

Enable the plugin and select **LUNA Voice Skin** under **Voice Satellite > Appearance** for your assistant. Choose Full or Docked and adjust Text size and Reactive there. LUNA keeps its dark LCARS palette across themes. Use Plugin Manager to review updates.

### Background

In **Full** mode, lower **Background** to see your dashboard behind the console. **Docked** keeps its own compact panel.

**We recommend Skin default or 100%.** Black is part of the LCARS design. It gives the coloured bands and lettering their distinctive contrast and keeps the conversation easy to read. A visible dashboard can compete with those details. With a solid black background, Kiosk Satellite can also skip drawing the dashboard during a turn, which helps keep animations smooth.

If a developer ZIP is already installed, Kiosk may require removing that local installation before switching to the repository. Removing a plugin deletes its settings; review and save any settings before doing so.

## Try the design

[Replay the conversation](https://iluminanti.github.io/luna-voice-skin-public/preview/) or open `preview/index.html` locally. Choose **Simulate Voice**. The silent demo uses fictional dialogue and audio levels. No Home Assistant connection is needed.

[Full portrait preview](docs/luna-browser-design-preview.jpg) · [Radar icon](assets/icon.png)

## From the wall to the wrist

[LCARS · The wall](https://github.com/Iluminanti/lcars-dashboard-public) · [LUNA · The voice](https://github.com/Iluminanti/luna-voice-skin-public) · [COM BADGE · The wrist](https://github.com/Iluminanti/lcars-dashboard-public/blob/main/docs/com-badge.md)

I work in **Photography & Technical Research** at [KHS.agency](https://khs.agency/). When I ask how warm the atelier is, I want to see whether the computer heard me before I start asking the same question again. 😄

That’s where the blue and orange came from. On my Xiaomi Redmi Pad the colours tell me whose turn it is. When the conversation ends, the dashboard comes back. On my Apple Watch Ultra 2, Assist starts its own conversation.

## How it works

Kiosk Satellite controls wake words, audio, visibility and how long answers remain on screen. LUNA receives text, state and relative audio levels. The meter shows relative activity. It cannot measure sound pressure in decibels.

The [device report](https://github.com/jxlarrea/kiosk-satellite/issues/1999#issuecomment-7894926589) covers LUNA 1.1.44 and Kiosk Satellite 2026.12.27. Opaque rendering with hybrid plugin overlays gave smooth fullscreen motion without a visible flash on that Redmi Pad.

- [Native view](src/local/luna/LunaView.java), [radar timing](src/local/luna/RadarMotion.java), and [host integration](src/local/luna/LunaPlugin.java)
- [Plugin manifest and capabilities](kiosk-satellite-plugin.json)
- [Lifecycle test](tests/VoiceLifecycleCheck.java) and [radar timing test](tests/RadarMotionCheck.java)

<details>
<summary><strong>For developers · Build, test and publish a release</strong></summary>

## Build and test

Source version: `1.1.54`

For contributors, use Java 17+, Android platform 35 and Android Build Tools. Set `ANDROID_HOME` and increment the manifest version before building a changed package.

```sh
scripts/build.sh
scripts/test.sh
```

The build fetches the pinned official SDK or uses a matching checkout in `KIOSK_PLUGIN_SDK`. Tests cover the simulated lifecycle, radar geometry, timing and text reveal. Check native rendering and pagination on a device. The browser error scene is illustrative.

For local testing, verify the checksum in `dist/` and use **Plugin Manager → Developer Tools → Install from ZIP**. Local installs do not receive repository updates. To revert, select the previous skin or disable LUNA.

### Publish a stable release

1. Update the manifest and source version above. Run `python3 scripts/check-release.py "$TAG"` with TAG set to the intended version, such as `v1.2.3`. Merge the reviewed source into main.
2. In [Release plugin](https://github.com/Iluminanti/luna-voice-skin-public/actions/workflows/release.yml), use **Run workflow** on **main** and enter the new tag. This authorizes publication once the checks pass. Do not create the tag or publish a release separately.
3. Actions creates a draft for the selected commit, builds and tests the plugin, then checks the ZIP, checksum and both manifests. It downloads the three draft assets and compares them byte for byte before publishing. Verify the resulting tag and installation.

If a build or prepublication check fails, inspect the run and draft. A retry refuses an existing draft or tag. Resolve the cause and review any draft removal separately. A failure during or after publication requires checking the actual release state before retrying.

</details>

## What’s new in 1.1.54

**Full** uses tighter line spacing for conversations (130% instead of 140%) at the same font size. Android rounds up to whole pixels and leaves room for accents and descenders.

**Docked** keeps its existing line spacing and includes the fixed reply positions described below.

## What’s new in 1.1.53

Docked reserves one line for your question and two for the reply. Short and long replies start in the same place. Larger text settings increase the panel height to keep all three lines visible.

## What’s new in 1.1.52

- **Full and Docked** now use a fixed baseline for each text size, with room for accents and descenders. Long replies scroll in whole lines.
- **Docked** uses slightly smaller text and more space between the question and reply. The orange reply sits one pixel higher. The radar, status and RX/TX meter stay in place.

## What’s new in 1.1.51

- **Docked** now has a larger radar on a square grid, with the channel badge on the left and the current state on the right. The level bar and percentage stay in place as RX switches to TX.
- **Long replies** in Full and Docked appear at a steadier pace. Once the last line settles, you have 4.5 seconds to read it before the first page returns, provided Kiosk Satellite keeps the overlay open.
- **Pagination** skips the extra page that used to repeat the final line. With system animations off, you can read each page without scrolling.

## The story

The radar has one little detail I kept coming back to. The rings change with the conversation, but the heartbeat in the centre stays orange. Watch the centre when the question turns into an answer.

*P.S. We’re living in the future. I just wanted mine to look a little more like Star Trek. 🖖*

## Inspiration & credits

- **Star Trek and LCARS** — the fictional design language that inspired this fan project.
- [Kiosk Satellite voice-skin documentation](https://github.com/jxlarrea/kiosk-satellite-plugins/blob/main/docs/voice-skins.md) — the host API and extension model.
- [TheLCARS](https://www.thelcars.com/colors.php) for the colour palette and [LCARdS Voice Skin](https://github.com/snootched/lcards-ks-voice-skin) for its classic LCARS frame — visual inspiration.
- [JarvisOS](https://github.com/javedsaikia/JarvisOS), [HA Visualisations](https://github.com/anchorapp100/ha-visualisations), and the community [GLaDOS avatar](https://community.home-assistant.io/t/glados-ai-animation-a-card-synchs-voice-assistant-to-animated-glados/989474) — animation inspiration.
- [Antonio typeface license](assets/antonio-ofl.txt) — the bundled font uses the SIL Open Font License.

LCARS and Star Trek belong to their respective rights holders. This independent fan project is not affiliated with or endorsed by them.

## Credit and reuse

Made for fun, shared for inspiration. If you build something with it, I’d love to see it. 😄

**Marko Polasek** · [Iluminanti](https://github.com/Iluminanti)<br>
Code assisted by OpenAI Codex.

*Live long and prosper. 🖖*

[Code · MIT](LICENSE) · [Guides and artwork · CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) · [Citation](CITATION.cff) · [JSON-LD](https://raw.githubusercontent.com/Iluminanti/Iluminanti/main/profile.jsonld)

<details>
<summary>Attribution and licence details</summary>

System concept, interface design and visual direction for LCARS, LUNA and COM BADGE by Marko Polasek (Iluminanti).

- Keep the MIT licence and copyright notice with copies or substantial portions of the code.
- When sharing original guides, diagrams or artwork, credit the author, link to the source and CC BY 4.0 licence, and indicate any changes.

Both licences allow commercial use. Credit for inspiration alone is optional. Third-party names, marks, fonts and other material retain their own terms.

</details>
