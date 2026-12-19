<div align="center">

# LUNA · Voice Skin

**A little Starfleet magic for your voice assistant.**

`HOME ASSISTANT` · `KIOSK SATELLITE` · `LCARS`

</div>

![LUNA browser design preview](docs/luna-browser-design-preview.jpg)

*Browser design preview with simulated dialogue and telemetry.*

## What is LUNA?

LUNA is a voice skin for Kiosk Satellite, designed to complement the [LCARS dashboard](https://github.com/Iluminanti/lcars-dashboard-public). It turns the assistant overlay into a communications console with animated rings, a conversation transcript, signal activity and channel telemetry. It supports full-screen and docked modes. Blue represents receiving, orange transmission, and the orange centre pulses like a heartbeat.

**Status: native tablet test.** Version 1.1.44 uses the native renderer and aligns the radar radii, dash patterns and offsets with the approved SVG. The square grid fills its cell and the COMMUNICATIONS heading follows the LCARS dashboard proportions. The plugin submits the overlay before requesting text. Font loading and graphics setup follow the first black draw. Fullscreen starts on black for three draws, then the native console fades in over 300 ms. Docked entry and both exits retain the host fade. Switching between fullscreen and docked skips the entry fade. The amber core glow fades smoothly while the ring outlines stay sharp. Replies pause briefly at punctuation and accelerate when a large amount of text arrives. The 820 ms startup lights the radar from the inside out, then reveals labels and values within a stable grid. All six telemetry fields remain available at compact sizes. The radar adds independent orbit drift, signal trails, sector scans, a double heartbeat and a brief speed lock during processing. Fullscreen requests opaque rendering on supported hosts. The COMMUNICATIONS heading has a small optical alignment adjustment, and the Antonio font uses no additional letter spacing. The link heading is slightly larger, RX/TX are aligned to the top and side edges, and voice pulses start after 160 ms. Outgoing waves have a small blur on supported canvases. Native typography uses spacing based on the browser reference. Received text is briefly buffered and progressively revealed, with smoother scrolling and one text layout draw per frame; the host controls how long the answer remains visible. Android tablet appearance, animation performance and exact visual parity still need device verification.

The previous [v1.1.17 WebView release](https://github.com/Iluminanti/luna-voice-skin-public/releases/tag/v1.1.17) remains available for comparison.

## Install and update in Kiosk Satellite

1. Enable plugins in **Settings → Plugin Manager** or Remote Admin.
2. Choose **Add plugin**, enter `https://github.com/Iluminanti/luna-voice-skin-public` and choose **Preview**.
3. Review the plugin and choose **Trust and install**. Enable it and select **LUNA Voice Skin** for the assistant under **Voice Satellite → Appearance**.
4. For later versions, use the update button on the plugin entry. Kiosk Satellite checks releases and asks you to review an update before installing it.

If a developer ZIP is already installed, Kiosk may require removing that local installation before switching to the repository. Removing a plugin deletes its settings; review and save any settings before doing so.

## Try the design

Open the [LUNA design preview](https://iluminanti.github.io/luna-voice-skin-public/preview/). To run it locally, open `preview/index.html` in a browser. It uses fictional dialogue and simulated audio levels, needs no Home Assistant connection, and has controls for replaying the animation. The preview is silent.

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
