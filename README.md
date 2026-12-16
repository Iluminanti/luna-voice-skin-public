<div align="center">

# LUNA · Voice Skin

**A little Starfleet magic for your voice assistant.**

`HOME ASSISTANT` · `KIOSK SATELLITE` · `LCARS`

</div>

![LUNA voice skin on a tablet](docs/luna-voice-skin-screenshot.jpg)

*LUNA on the tablet during a sample conversation.*

## What is LUNA?

LUNA is a native voice skin for Kiosk Satellite, designed to complement the [LCARS dashboard](https://github.com/Iluminanti/lcars-dashboard-public). It turns the assistant overlay into a communications console with animated rings, a conversation transcript, signal activity and channel telemetry. It supports full-screen and docked modes. Blue represents receiving, orange transmission, and the orange centre pulses like a heartbeat.

**Status: work in progress.** This is the v1.1.2 source snapshot. Native Android rendering and visual parity with the browser preview have not been verified on the target tablet. The browser preview is a separate design fixture, not a recording of the Android plugin. There is no public ready-to-install release in this repository.

## Try the design

Open [the browser preview](preview/index.html) locally. It uses fictional dialogue and simulated audio levels, needs no Home Assistant connection, and has controls for replaying the animation. The preview is silent.

## Build and test

The plugin requires Android 7.0+ and Kiosk Satellite **2026.11.14+**. Building requires Java 17+, Android platform 35 and Android Build Tools, with `ANDROID_HOME` configured.

```sh
scripts/build.sh
scripts/test.sh
```

The build script fetches the official Kiosk Satellite plugin SDK at a pinned revision, or uses `KIOSK_PLUGIN_SDK` if set to a checkout at that exact revision. It creates a Developer Tools ZIP and checksum in `dist/`; the test script uses the generated SDK JAR and simulates the plugin lifecycle. The tests do not verify Android rendering or answer pagination. Before building modified code, increment the manifest version so an existing package is not overwritten.

For a test installation, verify the ZIP checksum, then use **Plugin Manager → Developer Tools → Install from ZIP** in Kiosk Satellite. Enable it and choose **LUNA Voice Skin** under the desired assistant’s appearance settings. To undo, select the previous skin or disable the plugin.

## How it works

The host supplies the conversation text, state and normalized audio levels, and controls wake words, audio playback, overlay visibility, dismissal and answer hold. LUNA does not store conversation data or make network requests. Displayed levels are normalized samples, not calibrated sound measurements. The browser fixture uses sample values; its error scene is a visual proposal and does not establish that the plugin receives a native error event.

- [Native view](src/local/luna/LunaView.java) and [host integration](src/local/luna/LunaPlugin.java)
- [Plugin manifest and capabilities](kiosk-satellite-plugin.json)
- [Lifecycle test](tests/VoiceLifecycleCheck.java)

## The story

I’m Marko, a photographer and technical director. My work sits at the intersection of photography, technology and visual production. I’m interested in how things look, how they work and how they could work better.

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

The LUNA source is currently all rights reserved; no open-source license has been specified. The separately licensed Antonio font retains its own license.
