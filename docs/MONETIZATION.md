# WASL Monetization Plan

Status: approved product decision (2026-12-28)

## Product principles
- WASL remains free to download.
- Core offline messaging and local calling remain available without a paid subscription.
- Monetization is a combination of light advertising and an optional WASL Premium subscription.
- Never show ads during a voice call, while connecting to a nearby device, or inside the message composer.
- Ads must not interrupt incoming/outgoing messages or interfere with Bluetooth / Wi-Fi Direct discovery and transfers.
- Do not collect message content, contacts, call audio, or nearby-device data for advertising.

## Light advertising
- Use a reputable mobile ads provider only after account, app, consent, and policy setup are complete.
- Prefer a small banner in a non-critical screen (for example, the conversations/home screen).
- Set conservative frequency limits; no forced interstitials during communication flows.
- Hide ads for Premium subscribers.
- Provide required privacy disclosures and consent controls before requesting personalized ads. Where consent is absent, use the appropriate non-personalized or no-ad behavior according to provider and local requirements.

## WASL Premium
- Optional monthly and yearly plans can be evaluated after store billing is configured.
- Premium removes ads and may include non-essential customization features.
- Do not paywall core offline messaging, device discovery, or basic local calls.
- Do not set prices until supported billing markets, taxes, fees, and payout eligibility are verified.

## Implementation sequence
1. Keep this policy as the product baseline.
2. Add a monetization settings / Premium screen with clear free-vs-premium descriptions.
3. Integrate Google Play Billing for Android subscriptions and verify purchase state securely.
4. Integrate an ads SDK only in approved non-critical UI locations.
5. Add privacy/consent handling and test under offline and online conditions.
6. Verify subscriptions, restore purchases, cancellation state, ad removal, and failure cases.
7. Release only after policy review and real-device testing.

## Current implementation status
This document records the approved plan. It does not mean ads, billing, or subscription processing are implemented. No live ad unit IDs, billing products, signing keys, or payment credentials should be committed to this repository.
