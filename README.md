# Homelab Control Center Mobile

Natywny klient Android dla Homelab Control Center. Aplikacja obsługuje parowanie przez kod QR, fingerprint certyfikatu TLS, hosty/usługi, status, latencję, wyszukiwanie i automatyczne odświeżanie.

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

## Wersje testowe

Tag `v0.1.1-alpha` uruchamia workflow GitHub Actions, który buduje debugowy APK,
nazywa go `HomelabControlCenterMobile-v0.1.1-alpha-TEST.apk`, dodaje sumy
SHA-256 i publikuje całość jako wersję przedpremierową. Plik `TEST` służy wyłącznie
do testów, a nie dystrybucji produkcyjnej.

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

Jeżeli parowanie zgłasza brak połączenia albo limit czasu, sprawdź czy telefon i
komputer są w tej samej sieci LAN/VPN, serwer mobilny nadal działa i zapora systemowa
zezwala na port wskazany w kodzie QR.

## Bezpieczeństwo

- Jawny token parowania z QR jest używany tylko raz.
- Długotrwały token sesji jest szyfrowany przez `EncryptedSharedPreferences` i Android Keystore.
- Każde połączenie HTTPS wymaga dokładnego fingerprintu SHA-256 certyfikatu DER z kodu QR.
- Aplikacja blokuje ruch HTTP (`usesCleartextTraffic=false`).
- Nie zapisuje haseł Orbit ani haseł SSH.

Pełny protokół: `docs/MOBILE_PROTOCOL.md` w repozytorium Homelab Control Center.
