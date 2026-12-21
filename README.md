# Homelab Control Center Mobile

Natwyny klient Android dla Homelab Control Center. Aplikacja obsługuje parowanie przez kod QR, fingerprint certyfikatu TLS, hosty/usługi, status, latencję, wyszukiwanie i automatyczne odświeżanie.

## Wymagania

- Android Studio z Android SDK 37 i JDK 17+,
- telefon z Androidem 8.0 (API 26) lub nowszym,
- telefon i komputer z Homelab Control Center w tej samej sieci LAN/VPN,
- uruchomiony serwer mobilny HTTPS na komputerze.

## Budowanie

```powershell
Set-Location C:\Users\tobia\AndroidStudioProjects\HomelabControlCenterMobile
.\gradlew.bat assembleDebug
```

APK:

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Instalacja na fizycznym telefonie

1. Włącz na telefonie **Opcje programistyczne** i **Debugowanie USB**.
2. Podłącz telefon przez USB i zatwierdź odcisk komputera.
3. Sprawdź połączenie:

   ```powershell
   adb devices
   ```

4. Zbuduj i zainstaluj:

   ```powershell
   .\gradlew.bat installDebug
   ```

   Alternatywnie:

   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

5. W aplikacji PC otwórz **Ustawienia → Połącz aplikację mobilną**, uruchom serwer i kliknij **Nowy kod QR**.
6. Na telefonie wybierz **Skanuj kod QR** i przyznaj dostęp do kamery.
7. Po parowaniu sprawdź karty hostów i usług oraz ręczne/automatyczne odświeżanie.

## Bezpieczeństwo

- Jawny token parowania z QR jest używany tylko raz.
- Długotrwały token sesji jest szyfrowany przez `EncryptedSharedPreferences` i Android Keystore.
- Każde połączenie HTTPS wymaga dokładnego fingerprintu SHA-256 certyfikatu DER z kodu QR.
- Aplikacja blokuje ruch HTTP (`usesCleartextTraffic=false`).
- Nie zapisuje haseł Orbit ani haseł SSH.

Pełny protokół: `docs/MOBILE_PROTOCOL.md` w repozytorium Homelab Control Center.
