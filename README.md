# NSE OI Surge Scanner Pro

**Android scaffold** for fast detection of Open Interest surges and OI × LTP value across NSE F&O contracts using the official **DhanHQ API v2**.

> This is a **development scaffold**, not a finished production APK.  
> You must add your own Dhan Client ID + Access Token, complete the binary WebSocket packet parser, instrument master loader, Room persistence, ranking UI, and thorough testing.

## Key Design Decisions (DhanHQ Compliant)

| Rule | Implementation |
|------|----------------|
| Max 5 WebSocket connections | Enforced in `DhanWebSocketManager` |
| Max 5,000 instruments / connection | Enforced |
| Max 100 instruments per subscribe message | Enforced |
| Prefer live feed over REST Option Chain | Architecture is WebSocket-first |
| Never hardcode instruments | Instrument master must be downloaded dynamically |
| Secure credentials | Android Keystore via `EncryptedSharedPreferences` |
| OI × LTP labelling | Explicitly marked as **analytical proxy**, never called “turnover” |

Official documentation: https://docs.dhanhq.co/

## Important Costs

- **Trading APIs**: Free
- **Data APIs** (Live Market Feed, historical charts, Option Chain with Greeks, expired options): Usually require paid Data plan (check current pricing on dhan.co – historically ~₹499/month)

## Project Structure

```
app/src/main/java/com/nseoi/surgescanner/
├── data/
│   ├── local/          # SecureCredentialStore, Room (to be expanded)
│   ├── remote/         # DhanApiService, WebSocket manager
│   ├── model/          # Instrument, OiSnapshot, OiValueMetrics
│   └── repository/
├── domain/
│   └── usecase/        # OiValueCalculator (core engine)
├── presentation/
│   ├── ui/screens/     # Home, Live Scanner, OI Value, Settings
│   └── MainActivity.kt
└── util/
```

## How to Build the Debug APK

1. Install **Android Studio** (latest stable) + Android SDK 35.
2. Open the project folder `NseOiSurgeScannerPro`.
3. Let Gradle sync (first time may download dependencies).
4. In **Settings** screen of the app (or temporarily in code for testing) enter your Dhan Client ID and Access Token.  
   Tokens expire (typically ~24 h) – implement refresh as needed.
5. Build:
   ```bash
   ./gradlew assembleDebug
   ```
6. APK location:
   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```
7. Install on device/emulator (Android 8.0+ / API 26+).

For release:
```bash
./gradlew assembleRelease
```
(You must configure a signing keystore.)

## What is Already Implemented

- Clean Architecture package layout
- Jetpack Compose + Material 3 UI skeleton (4 main screens)
- Secure credential storage (Keystore)
- OI Value calculation engine (`OiValueCalculator`) with correct labelling
- WebSocket connection pool respecting official Dhan limits
- Foreground service stub + notification channels
- Rate-limit aware design notes

## What You Still Need to Complete

1. **Instrument Master** download & parsing (CSV from Dhan) → Room
2. **Binary packet decoder** for Live Market Feed (OI, LTP, Volume, etc.) – follow current Dhan packet layout exactly
3. Prioritization & rotation logic when > 25,000 contracts exist
4. Full ranking tables, filters, watchlist, alerts
5. Historical data download + local aggregation for custom timeframes
6. Direction score / multi-strike logic
7. Proper reconnect, battery optimisation, subscription recovery
8. Unit & instrumentation tests
9. Release signing & Play Store compliance (if publishing)

## Safety & Compliance Notes

- Never commit real tokens or client IDs.
- Respect Dhan rate limits and WebSocket capacity.
- Do not claim “all strikes of all F&O stocks are monitored live” when subscription capacity is exceeded – show real coverage.
- OI × LTP is an analytical proxy only.

## License / Usage

This scaffold is provided for educational and development purposes.  
You are responsible for complying with DhanHQ terms of use, SEBI regulations, and Android platform policies.

---

**Next steps after cloning**

```bash
git init
git add .
git commit -m "Initial scaffold – NSE OI Surge Scanner Pro (DhanHQ compliant)"
git remote add origin <your-github-repo>
git push -u origin main
```

Happy building. Prioritise the binary parser + instrument master + prioritised subscription logic first.
