# WASL

Offline Android Messenger.

## Product decisions
- Android app with Arabic RTL interface.
- Offline nearby communication roadmap using Bluetooth and Wi-Fi Direct.
- Free download with light, non-intrusive ads and optional WASL Premium subscription.
- Core offline messaging and basic local calling are not paywalled.
- No ads during calls or communication flows.

See [the approved monetization plan](docs/MONETIZATION.md).

## Current status
- Initial Android application structure created.
- Jetpack Compose starter home screen added.
- Android nearby-device permissions declared for future Bluetooth and Wi-Fi Direct features.
- Monetization policy documented; ads and billing are not yet integrated.

## Build
Open this repository in Android Studio, use JDK 17, and build the `app` module.

## Roadmap
1. Device discovery and connection over Bluetooth.
2. Local peer-to-peer connection over Wi-Fi.
3. Offline text messaging and conversation history.
4. Local voice calling.
5. Monetization UI, Google Play Billing, and carefully placed ads.
6. Connection, privacy, billing, and real-device testing.

**Note:** Offline messaging, device connections, local calls, ads, and subscription processing are not implemented in this starter version yet.
