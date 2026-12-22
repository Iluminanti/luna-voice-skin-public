<div align="center">

# LUNA · Voice Skin

**A little Starfleet magic for your voice assistant.**

`HOME ASSISTANT` · `KIOSK SATELLITE` · `LCARS`

</div>

![LUNA browser design preview](docs/luna-browser-design-preview.jpg)

*Browser design preview with simulated dialogue and telemetry.*

## What is LUNA?

LUNA is a voice skin for Kiosk Satellite, designed to complement the [LCARS dashboard](https://github.com/Iluminanti/lcars-dashboard-public). It turns the assistant overlay into a communications console with animated rings, a conversation transcript, signal activity and channel telemetry. It supports full-screen and docked modes. Blue represents receiving, orange transmission, and the orange centre pulses like a heartbeat.

<img src="assets/icon.png" width="72" alt="LUNA radar icon">

## Installation

### Community Plugins (Recommended)

Use the button below to open LUNA Voice Skin in Kiosk Satellite. Review the plugin before choosing **Trust and install**.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=Iluminanti/luna-voice-skin-public)

Once listed in [Community Plugins](https://kiosksatellite.com/plugins/), search for `LUNA Voice Skin` in **Settings > Plugin Manager > Browse plugins**. If it is missing, use the manual steps below.

### Manual

1. Open **Settings > Plugin Manager** in Kiosk Satellite and turn on **Enable Plugins**.
2. Choose **Add plugin**, paste `https://github.com/Iluminanti/luna-voice-skin-public` and choose **Preview**.
3. Review the plugin and choose **Trust and install**.

### Choose the skin

Enable the plugin and select **LUNA Voice Skin** under **Voice Satellite > Appearance** for your assistant. Choose Full or Docked and adjust Text size and Reactive there. Fullscreen keeps an opaque black background and a fixed dark palette regardless of Theme and Background settings. Use Plugin Manager to review updates.

If a developer ZIP is already installed, Kiosk may require removing that local installation before switching to the repository. Removing a plugin deletes its settings; review and save any settings before doing so.

## From the wall to the wrist

On my [LCARS dashboard](https://github.com/Iluminanti/lcars-dashboard-public) I can glance at the atelier temperature. When my hands are full, I ask the same question aloud. The tablet opens LUNA, the radar pulses and the answer appears where I expect it. When Kiosk Satellite dismisses the overlay, the dashboard is there again.

**COM BADGE** takes the same idea to a watch. The instrument changes while the frame and the Assist shortcut stay put. The [watch grid and examples](https://github.com/Iluminanti/lcars-dashboard-public/blob/main/docs/com-badge.md) show how to try this on another display. Each device starts its own voice turn. LUNA works with any dashboard.

![Simulated conversation showing the atelier temperature](assets/voice-skin.png)

*The picker thumbnail comes from the browser demo. It uses fictional readings.*

## Try the design

Open the [LUNA design preview](https://iluminanti.github.io/luna-voice-skin-public/preview/). To run it locally, open `preview/index.html` in a browser. It uses fictional dialogue and simulated audio levels, needs no Home Assistant connection, and has controls for replaying the animation. The preview is silent.

On a Redmi Pad with Kiosk Satellite 2026.12.27 and LUNA 1.1.44, fullscreen animation was smooth with no visible flash using opaque rendering and hybrid plugin overlays. See the [device report](https://github.com/jxlarrea/kiosk-satellite/issues/1999#issuecomment-7894926589) for the comparison. Results may vary by device.

## Build and test

The plugin requires Android 7.0+ and Kiosk Satellite **2026.11.14+**. Building requires Java 17+, Android platform 35 and Android Build Tools, with `ANDROID_HOME` configured.

```sh
scripts/build.sh
scripts/test.sh
```

The build script fetches the official Kiosk Satellite plugin SDK at a pinned revision, or uses `KIOSK_PLUGIN_SDK` if set to a checkout at that exact revision. It creates a Developer Tools ZIP and checksum in `dist/`; the test script uses the generated SDK JAR, simulates the plugin lifecycle, and checks radar timing, relay geometry, text reveal and native dimensions and patterns against the design preview. The tests do not verify Android rendering or answer pagination. Before building modified code, increment the manifest version so an existing package is not overwritten.

For developer testing, verify the ZIP checksum and use **Plugin Manager → Developer Tools → Install from ZIP**. Local ZIP installations do not receive repository update checks. To revert, select the previous skin or disable the plugin.

Releases are built and uploaded by GitHub Actions from the release tag. The workflow uses the pinned official SDK, builds the ZIP and runs the lifecycle test before uploading the ZIP, checksum and generated manifest. A published stable release is required for repository installation; prereleases are not discovered by Kiosk Satellite.

## How it works

The host supplies the conversation text, state and normalized audio levels, and controls wake words, audio playback, overlay visibility, dismissal and answer hold. LUNA does not store conversation data or make network requests. Displayed levels are normalized samples, not calibrated sound measurements. The browser fixture uses sample values; its error scene is a visual proposal and does not establish that the plugin receives a native error event.

- [Native view](src/local/luna/LunaView.java), [radar timing](src/local/luna/RadarMotion.java), and [host integration](src/local/luna/LunaPlugin.java)
- [Plugin manifest and capabilities](kiosk-satellite-plugin.json)
- [Lifecycle test](tests/VoiceLifecycleCheck.java) and [radar timing test](tests/RadarMotionCheck.java)

## The story

I’m Marko Polasek, a photographer and technical director. My work sits at the intersection of photography, technology and visual production. I’m interested in how things look, how they work and how they could work better.

LUNA is my personal project combining smart home technology, Star Trek, design and experimentation with AI.

I’m not a software developer. I develop the concept, visual direction and functional requirements, and I experiment and test. AI helps me turn my ideas into working code.

## Inspiration & credits

- **Star Trek and LCARS** — the fictional design language that inspired this fan project.
- [Kiosk Satellite voice-skin documentation](https://github.com/jxlarrea/kiosk-satellite-plugins/blob/main/docs/voice-skins.md) — the host API and extension model.
- [TheLCARS color reference](https://www.thelcars.com/colors.php) and the [LCARS community voice skin](https://lcards.unimatrix01.ca/configuration/kiosk-satellite/voice-skin.html#presets) — visual references.
- [JarvisOS](https://github.com/javedsaikia/JarvisOS), [HA Visualisations](https://github.com/anchorapp100/ha-visualisations), and the community [GLaDOS avatar](https://community.home-assistant.io/t/glados-ai-animation-a-card-synchs-voice-assistant-to-animated-glados/989474) — animation inspiration.
- [Antonio typeface license](assets/antonio-ofl.txt) — the bundled font uses the SIL Open Font License.
- **OpenAI Codex** — AI assistance with development and refinement; the project is human-directed.

LCARS and Star Trek belong to their respective rights holders. This independent fan project is not affiliated with or endorsed by them.

## Credit and reuse

If this inspires something you make, I’d love a small mention in your README, credits or About screen. Feel free to use this line.

> LCARS · LUNA · COM BADGE — system concept, interface design and visual direction by [Marko Polasek (Iluminanti)](https://github.com/Iluminanti).

A [machine-readable citation](CITATION.cff) is available for this project.

The original code is available under the [MIT License](LICENSE). Keep its copyright and license notice with copies or substantial portions of the code.

My original guides, grid diagrams and artwork are licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). When sharing them, credit Marko Polasek (Iluminanti), link to the source and license, and indicate any changes. Both licenses allow commercial use. A mention for inspiration alone is always welcome and entirely optional.

These permissions cover only my contributions. Star Trek, LCARS and third-party names, marks, fonts and other material remain subject to their respective rights.

*Live long and prosper. 🖖*
