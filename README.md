# AppHub Android

Lahek Android Hub APK za hiter dostop do osebnih PWA in spletnih aplikacij na **PC** (Tailscale MagicDNS), **TrueNAS** (Tailscale MagicDNS) in **Web / cPanel** (`http://` in `https://`).

## Funkcionalnosti
- **1 aplikacija = 1 URL** + jasna oznaka `PROD` / `DEV` ter gostovanja (`PC`, `TrueNAS`, `Web`).
- **Vzporedno preverjanje stanja po portih** (~300 ms) za več sočasnih aplikacij na istem PC-ju in TrueNAS-u.
- **Zaznava Tailscale VPN-ja** v zgornji vrstici z 1-tap zagonom Tailscale aplikacije.
- **Chrome Custom Tabs** za hiter zagon `http://` in `https://` aplikacij z ohranjenimi Chrome prijavami, gesli in piškotki.
- **Bližnjice na domačem zaslonu (Pinned Shortcuts)** + dinamične bližnjice ob dolgem pritisku na ikono AppHub. Urejanje URL-ja v AppHubu samodejno posodobi obstoječe pripete ikone.
- **Urejanje v aplikaciji + JSON uvoz/izvoz in oddaljena sinhronizacija** brez ponovnega buildanja APK-ja.

## Lokalna gradnja (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

APK datoteki se ustvarita v:
- `app/build/outputs/apk/release/app-release.apk` (priporočeno za namestitev na telefon)
- `app/build/outputs/apk/debug/app-debug.apk`
