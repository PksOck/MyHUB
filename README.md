# MyHub Android

Minimalističen, hiter Android Hub APK za 1-tap dostop do osebnih PWA in spletnih aplikacij na **PC** (Tailscale MagicDNS), **TrueNAS** (Tailscale MagicDNS) in **Web / cPanel** (`http://` in `https://`).

## Značilnosti
- **4-stolpčna mreža brez filtrov:** ločeni sekciji *Produkcija* in *Razvoj* — 1 tap vedno takoj odpre aplikacijo prek **Chrome Custom Tabs**, dolg pritisk odpre spodnji predal (*Pripni na zaslon*, *Uredi*, *Izbriši*, podrobnosti URL-ja in stanja).
- **Status izključno kot čista zelena/rdeča pika na logotu:** vzporedno preverjanje portov (`200–399` ter `401/403` = zelena; `404`, zaprt port, TLS napaka = rdeča s točno razlago v predalu).
- **Samodejni prevzem PWA ikon:** prebere `manifest.webmanifest` / `manifest.json` (`maskable` ali navadne ikone), `apple-touch-icon` ali `favicon`, jih predpomni lokalno po posameznem `host:port` (tudi za pripete bližnjice na domačem zaslonu) in uporabi eleganten *Newsreader* monogram, če aplikacija nima ikone.
- **Vgrajeni temi in tipografija:** **Botanical Linen** (dnevna) in **Midnight Slate** (nočna) z vgrajenimi pisavami **Newsreader**, **DM Sans** in **IBM Plex Mono** (`res/font/`, s polno podporo za `č, š, ž`).
- **Nastavitve v zgornji vrstici (`⚙`):** dodajanje novih aplikacij, izbira teme (`Samodejno` / `Botanical Linen` / `Midnight Slate`), JSON uvoz/izvoz in sinhronizacija iz oddaljenega URL-ja ter osvežitev vseh PWA ikon.

## Lokalna gradnja (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

APK datoteki se ustvarita v:
- `app/build/outputs/apk/release/app-release.apk` (priporočeno za namestitev na telefon)
- `app/build/outputs/apk/debug/app-debug.apk`
