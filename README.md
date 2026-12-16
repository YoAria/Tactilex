<div align="center">

# ⚡ TactileX

**Next-Generation Android 16 Haptic Engine, PWLE Waveform Studio & Live Update Playground**

[![Android 16](https://img.shields.io/badge/Android-16%20(API%2036)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%20You-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Built with AI](https://img.shields.io/badge/Built%20with-100%25%20AI-FF2E5B?style=for-the-badge&logo=sparkles&logoColor=white)](#-ai-transparency-notice)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge)](https://www.gnu.org/licenses/gpl-3.0)

*A native Android application built to push modern X-Axis Linear Resonant Actuators (LRA) to their physical limits—featuring 68+ hardware haptic effects, Android 16 PWLE curves, Predictive Back animations, and AOD Live Update notifications.*

</div>

---

## 🤖 AI Transparency Notice

> **This entire project—including its Kotlin/Jetpack Compose architecture, Android 16 PWLE haptic engine, procedural audio synthesizer, UI design, and GitHub Actions CI pipeline—was 100% built with Artificial Intelligence.**
>
> It serves as an open-source experiment demonstrating how modern AI can craft native, hardware-level Android experiences from scratch.

---

## ✨ Key Features

### 1. Complete 6-Layer Haptic Encyclopedia (68+ Effects)
Unlike web-based or basic vibration apps, **TactileX** talks directly to the Android `VibratorManager` and hardware LRA driver:

| Layer / Android API | Count | Highlights |
| :--- | :---: | :--- |
| **Hardware LRA Primitives** (`VibrationEffect.Composition`) | **8 / 8** | `THUD`, `CLICK`, `SPIN`, `QUICK_RISE`, `SLOW_RISE`, `QUICK_FALL`, `TICK`, `LOW_TICK` with dynamic scaling |
| **Android 16 PWLE Envelopes** (`BasicEnvelopeBuilder` & `WaveformEnvelopeBuilder`) | **14** | Real-time frequency (Hz) & sharpness control: *Cat Purr, Rocket Launch, Bouncing Spring, Sub-Bass Drop, Glass Shatter, Warp Drive, Hz Sweep* |
| **Multi-Primitive Compositions** | **16** | Physical simulations: *Safe Lock, Cherry Blue Switch, Industrial Lever, Shotgun Pump, Pinball Bumper, Geiger Counter, DSLR Shutter* |
| **Predefined OS Effects** | **4** | `EFFECT_CLICK`, `EFFECT_DOUBLE_CLICK`, `EFFECT_HEAVY_CLICK`, `EFFECT_TICK` |
| **Amplitude Waveforms** | **6** | 24-to-30 step smooth amplitude curves (*Sine Fade, Morse S-O-S, ECG, Siren*) |
| **View Haptic Constants** (`HapticFeedbackConstants`) | **20** | Full coverage of Android UI feedback constants up to API 36 |

### 2. Android 16 Live Update Notifications (AOD & Lock Screen)
Uses `androidx.core:1.17.0` **`NotificationCompat.ProgressStyle`** with multi-colored segments, milestone points, custom tracker icons, and Status Bar chips (`setShortCriticalText`):
- **4-4-4-4 Box Breathing:** 4-color AOD progress bar synced with `SLOW_RISE`, `LOW_TICK`, `QUICK_FALL`, and `THUD`.
- **Tactile Focus (Pomodoro):** 25-minute multi-stage AOD tracker with minute pulses.
- **60 BPM Heartbeat & 4/4 Metronome:** Real-time rhythmic sessions controllable directly from the lock screen.

### 3. Interactive Lab & Haptic Mini-Games
- **Mechanical Safe Cracker:** 36-notch rotary dial that reveals the hidden pin purely through `THUD` feedback.
- **PWLE & Composition Studio:** Draw custom intensity/sharpness curves or chain hardware primitives live.
- **Physical Fidget Deck:** 4 mechanical key switches, heavy industrial lever, 7-detent magnetic slider, and hold-to-charge plasma reactor.
- **Gravity Arena:** Uses the phone's real accelerometer to bounce a steel ball off the screen edges with velocity-scaled impacts.
- **Blind Pulse Memory:** Play Simon Says with your eyes closed using only haptic textures.

### 4. Modern Expressive UI
- **Material You (Dynamic Color):** Supports AMOLED Pure Black + Dynamic Color, Auto System Material You, and Expressive Crimson Dark.
- **Interactive 18×9 Dot-Matrix LED Visualizer:** Ripples on every haptic impulse and responds to finger drags with real LRA ticks.
- **Predictive Back Gesture:** Smooth edge-swipe scaling, corner rounding, and tactile confirmation across all sub-screens.
- **Procedural Audio Engine:** Zero external sound files—synthesizes crisp mechanical tones in real time via `AudioTrack`.

---

## 📥 Download & Installation

1. Go to the **[Releases](../../releases)** page (or the latest green build in **[Actions](../../actions)**).
2. Download the **`app-debug.apk`** file and install it on your Android device (Android 10+ supported; **Android 16 recommended** for native PWLE & AOD Live Updates).
3. To enable **AOD Live Updates** on Android 16:
   - Open **TactileX → Settings → Card `02` (Live Updates AOD)** and grant the *Promoted Notifications* permission.

---

## 🛠️ Building from Source

This repository includes a ready-to-use GitHub Actions workflow (`.github/workflows/build.yml`). Simply fork the repository and run the workflow to automatically compile the APK, or build locally with:

```bash
gradle assembleDebug
```

---

## 🙏 Inspirations & Open-Source Credits

No third-party application code was copied into this project. All source code was written from scratch, inspired by the design philosophy and ideas of:
- **[ZedSecure](https://github.com/CluvexStudio/ZedSecure)** — Visual inspiration for the dark dot-matrix telemetry layout and expressive Bento cards.
- **[tremor](https://github.com/vadiole/tremor)** — Conceptual inspiration for clean, hardware-focused Android haptic testing.

Built using open-source libraries under the **Apache License 2.0**:
- Kotlin & Kotlinx Coroutines
- AndroidX Core & Lifecycle
- Jetpack Compose & Material 3

---

## 📄 License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for details.
