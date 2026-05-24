# Kozi — Privacy-First Proximity Chat

Kozi is a decentralized, zero-knowledge, proximity-based social application for Android. It allows users who meet in person to connect and chat later without ever sharing phone numbers, emails, usernames, or social media handles. 

This repository contains:
1. **Android App Foundation:** A modern Jetpack Compose application with local Room DB, AES-GCM encryption, Plus Code conversion, and an interactive simulation panel.
2. **Proximity Broker (Backend):** A lightweight Node.js/Express server that acts as a secure, blind bulletin board for encrypted proximity beacons.

---

## 🔒 The Zero-Knowledge Proximity Protocol

To ensure absolute privacy, Kozi does not track your location on a central server, nor does it share your coordinates with other users. Instead, it uses **coarse Plus Code grids** combined with **deterministic cryptographic slots**:

1. **Pairing:** When two people meet in person, they scan a QR code containing their contact names, queue addresses, and a cryptographically strong `sharedSecret` generated on-the-spot.
2. **Going Dormant:** The conversation goes dormant. Both devices stop active communication.
3. **Slot Derivation:** Periodically (e.g., hourly), both devices calculate a transient slot ID using their shared secret:
   $$\text{SlotID} = \text{Hash}(\text{sharedSecret} + \text{DateString})$$
4. **Coarse Location Hash:** Each device gets its current location and translates it into an 8-character Plus Code (e.g., `8FVC9G8F`, representing a $250\text{m} \times 250\text{m}$ square).
5. **Publishing:** The device encrypts this Plus Code prefix using the `sharedSecret` and uploads it to the public broker at the derived `SlotID`:
   $$\text{Payload} = \text{Encrypt}(\text{PlusCodePrefix}, \text{sharedSecret})$$
6. **Local Comparison:** Both devices download all payloads uploaded to `SlotID`. They decrypt them locally using their `sharedSecret`. If one of the decrypted payloads matches their own current Plus Code prefix, **a proximity match is detected**!
7. **The Alert:** The user gets a system notification: *"Alice might be nearby. Up for coffee?"*. The user can then click the notification to activate the chat and message Alice.

*Crucially: The broker server only sees transient, random 16-character Slot IDs and fully encrypted payloads. It never learns who you are (there are no accounts) or where you are.*

---

## 📂 Project Structure

```
kozi/
├── broker/                 # Node.js Proximity Broker
│   ├── server.js           # REST API for encrypted beacon exchange
│   └── package.json
├── gradle/
│   └── libs.versions.toml  # Dependency version catalog
├── app/
│   ├── build.gradle.kts    # Android app build configuration
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/kozi/app/
│       │   ├── MainActivity.kt        # Multi-screen UI (Main, Chat, Connect)
│       │   ├── crypto/
│       │   │   └── CryptoUtils.kt     # AES-GCM and Slot Hash utility
│       │   ├── data/
│       │   │   └── Database.kt        # Room DB entity, DAO, and Provider
│       │   └── location/
│       │       └── LocationHelper.kt  # Open Location Code translator
│       └── res/
│           └── values/
│               ├── colors.xml
│               └── themes.xml
├── build.gradle.kts        # Root gradle build configuration
└── settings.gradle.kts     # Gradle settings
```

---

## 🚀 How to Run & Test

### 1. Run the Proximity Broker
On your machine, start the local backend broker:
```bash
cd broker
npm install
npm start
```
The broker will run at `http://localhost:3000`.

### 2. Build the Android App
The repository contains a fully configured Gradle wrapper. You can build the app from the command line:
```bash
# Compile and build the debug APK
./gradlew assembleDebug
```
Ensure you have the `$ANDROID_HOME` environment variable pointed to your Android SDK (e.g., `/home/joop/Android/Sdk`).

---

## ☕ Verification Flow (Interactive Demo)

We built an **interactive simulation board** directly inside the Android app to make testing all states easy without leaving your desk:

1. **Launch the App:** You will see a list of two pre-seeded conversations: **Bob** (Active connection with mock message history) and **Alice** (Dormant connection).
2. **Trigger Proximity:** Tap the **"Trigger Match"** button. This simulates the background worker detecting that your Plus Code prefix matches Alice's slot:
   - A high-priority system notification fires: *"Coffee Opportunity! Alice might be nearby."*
   - An animated golden banner appears at the top of the main screen.
3. **Connect & Chat:** Click the banner or tap "Let's Chat". This wakes up the link. You will be taken to a private chat room.
4. **Send Message:** Type a message and tap send. The message is encrypted via AES-GCM using Alice's shared secret, saved to the Room database, and rendered.
5. **Go Dormant:** Click the **"Go Dormant"** button in the chat header. The connection is set back to dormant status, the notification banner disappears, and Alice moves back to the dormant list, waiting for the next encounter.
6. **Scan Simulation:** Go to the Connect screen (+ button) and type a new contact name (e.g., "Charlie"). Click "Simulate Scan Successful" to establish a new dormant link with custom keys.

---

## 🛠️ Next Steps for Full Implementation

If you want to transition this foundation into a production-ready application, here are the exact tasks to implement next:

1. **Background Service (WorkManager):**
   Implement the `ProximityWorker.kt` (already declared in the build files) to run every 15 minutes. It should read the physical GPS, convert it to a Plus Code, and poll the broker for active slot updates.
2. **Network Queue Client (SimpleX-Style Messaging):**
   Instead of just saving messages locally, integrate a network queue reader. When a chat is active, the app should send encrypted payloads to `theirInboxQueue` and poll `myInboxQueue` for incoming messages.
3. **QR Camera Integration:**
   Update `ConnectScreen.kt` to launch the `play-services-code-scanner` client to read physical QR codes from another device, extracting the connection metadata.
