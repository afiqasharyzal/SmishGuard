# SmishGuard mobile (Android)

Two parts:
1. `server.py` on your PC runs predict_email.py and your trained models.
2. `android/` is the Android app (Kotlin + Jetpack Compose, white/blue).

## 1. Start the scan server (PC)
For link scans, save your key in a file named `.env` beside `server.py` as
`VIRUSTOTAL_API_KEY=your_key_here`. Restart the server after editing.
A nonempty environment variable takes precedence. Keep this file private.
Tap **Scan with VirusTotal** below an incoming link to share that URL with VirusTotal.

    .\venv\Scripts\pip.exe install flask        (first time only)
    .\venv\Scripts\python.exe server.py
It prints the addresses to use. If a real phone can't connect, allow Python
through Windows Firewall for private networks (port 5000).

## 2. Build the app
1. Install Android Studio and open the `android` folder. Let Gradle sync.
2. Emulator: press Run. Server address 10.0.2.2:5000 already works.
   Real phone: enable USB debugging, press Run, then open Settings in the app
   and enter http://<PC Wi-Fi IP>:5000.
3. Allow the SMS and notification permissions when asked.

## Notes
- Android only. iOS does not let apps read SMS.
- Same features as the desktop app: Samples menu, Receive message, replies, clear, scanner status bar, details.
- Replies in a real conversation are sent as real SMS (needs the SMS send permission; carrier rates apply).
  They are stored inside SmishGuard only, so they won't show in your default messaging app.
- Demo conversations (Samples / Receive message) never leave the app.
- Clear demo messages removes only what SmishGuard stored. Real SMS are never deleted.
- Traffic to the server is plain HTTP on your local network. Use it on trusted Wi-Fi.
- Google Play restricts READ_SMS; installing the APK yourself is fine.

## App layout
Bottom bar: Messages (left) | Home (middle) | Account (right).
- Home: "My detections" (computed from messages on this phone) and "Community"
  totals from server.py (data/global_stats.json), plus recent detections.
- Account: profile name, permissions, alert toggle, scan server address, clear demo data.
- "Community" means every phone that uses YOUR server. A worldwide count would need a hosted server.
