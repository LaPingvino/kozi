# Kozi

A privacy-first proximity overlay for Android. Notifies you when someone you've
paired with — a friend you met at a conference, a buddy from a meetup — is
roughly nearby, so you can grab a coffee.

Messaging is delegated to [SimpleX](https://simplex.chat), via the companion Go
reimplementation [`simplex-go`](../simplex-go). Kozi adds only the proximity
layer: coarse-grid location beacons, daily-rotating slot derivation, and
notifications.

## Status

Early rework. The current codebase is a slimmed scaffold; the proximity worker
is stubbed pending `simplex-go` integration.

## Architecture

```
kozi (this repo)                    simplex-go (sibling repo)
─────────────────                   ──────────────────────────
Kotlin + Compose UI    ──depends─►  Pure Go SimpleX protocol stack
Plus Code helper                    (SMP client, agent, double ratchet)
Proximity worker                    Compiled to AAR via gomobile
Notification overlay
```

Chat itself happens inside SimpleX (deep-linked from a proximity notification).
Kozi just notices when a paired buddy is in the same Plus Code grid and pings
you.

## Privacy properties

- No accounts, no usernames, no contact upload
- Each pair shares a secret established by in-person QR scan
- Proximity beacons live on rotating slot IDs derived from `H(secret || date)`
- Location resolution capped at coarse Plus Code grids (~250m × 250m)
- Messaging cryptography is whatever SimpleX provides (E2E, dormant queues,
  no central identity)

## Build

```bash
./gradlew assembleDebug
```

Requires Android SDK at `$ANDROID_HOME` (or `local.properties` `sdk.dir=...`).

## License

AGPL-3.0.
