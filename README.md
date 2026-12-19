# SafeSHE - Women Safety App (Android, Kotlin + Firebase)

Built from the "Women Safety Mobile App Development (SafeSHE)" project report.

## Features (mapped to the report)
- Splash -> Register / Login (Firebase Authentication)
- PANIC button: texts your live Google Maps location to all emergency contacts every N seconds
  and calls the first contact; "I'm safe" stops it and notifies contacts
- Emergency contacts saved in Firebase Realtime Database (cached locally for offline SMS)
- Shake phone 3 times -> loud siren (foreground service, works in background)
- Basic women's laws screen (India) with helpline numbers
- Self-defence tips + tutorial video link
- SMS alert settings (custom message and interval)
- Weather-themed home screen (OpenWeatherMap, optional)

## Setup (5 minutes)
1. Open this folder in **Android Studio** (Koala or newer). Let Gradle sync.
2. Firebase Console -> create a project -> add Android app with package `com.safeshe.app`.
   Download `google-services.json` into `app/` (delete `google-services.json.TEMPLATE`).
3. In Firebase enable **Authentication > Email/Password** and create a **Realtime Database**.
   Rules for testing (each user can only read/write their own data):
   ```json
   { "rules": { "users": { "$uid": { ".read": "auth.uid === $uid", ".write": "auth.uid === $uid" } } } }
   ```
4. Optional weather: put your OpenWeatherMap key in `gradle.properties` (`OWM_API_KEY=...`).
5. Run on a real phone with a SIM (SMS/calls/GPS do not work on most emulators).
   Allow location, SMS, phone and notification permissions when asked.

## Notes
- Always test with a friend's number first. SMS charges may apply.
- Google Play restricts SMS/Call permissions; for store release you would need to
  submit a permissions declaration or switch to a server-based SMS service.
- Law information is general awareness, not legal advice.
