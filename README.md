# MyHub Android

Minimalističen, hiter Android Hub APK za 1-tap dostop do osebnih PWA in spletnih aplikacij na **PC** (Tailscale MagicDNS), **TrueNAS** (Tailscale MagicDNS) in **Web / cPanel** (`http://` in `https://`).

## Značilnosti
- **Prilagodljiva mreža z iskanjem in priljubljenimi:** ločeni sekciji *Produkcija* in *Razvoj* — 1 tap vedno takoj odpre aplikacijo prek **Chrome Custom Tabs**, dolg pritisk odpre spodnji predal (*Pripni na zaslon*, *Uredi*, *Izbriši*, podrobnosti URL-ja in stanja).
- **Status izključno kot čista zelena/rdeča pika na logotu:** vzporedno preverjanje portov (`200–399` ter `401/403` = zelena; `404`, zaprt port, TLS napaka = rdeča s točno razlago v predalu).
- **Samodejni prevzem PWA ikon:** prebere `manifest.webmanifest` / `manifest.json` (`maskable` ali navadne ikone), `apple-touch-icon` ali `favicon`, jih predpomni lokalno po posameznem `host:port` (tudi za pripete bližnjice na domačem zaslonu) in uporabi eleganten *Newsreader* monogram, če aplikacija nima ikone.
- **Vgrajeni temi in tipografija:** **Botanical Linen** (dnevna) in **Midnight Slate** (nočna) z vgrajenimi pisavami **Newsreader**, **DM Sans** in **IBM Plex Mono** (`res/font/`, s polno podporo za `č, š, ž`).
- **Nastavitve v zgornji vrstici (`⚙`):** dodajanje novih aplikacij, izbira teme (`Samodejno` / `Botanical Linen` / `Midnight Slate`), JSON uvoz/izvoz in sinhronizacija iz oddaljenega URL-ja ter osvežitev vseh PWA ikon.

## Uporaba kataloga v različici 1.2

Na zavihku **Strežniki** dodaj strežnik in njegovo neobvezno ime DNS. Pri dodajanju aplikacije izberi strežnik in vpiši denimo `8082/skladisce` ali celoten URL. Privzeti DNS je predloga za nove vnose. Vsaka aplikacija ima svoj naslov, vrata, pot in okolje. Priljubljeno označiš z dolgim pritiskom.

MyHub ob vrnitvi preveri naslove, katerih meritev je starejša od minute. Ob menjavi omrežja preveri znova. Osvežitev v podrobnostih strežnika zajame njegove aplikacije, v podrobnostih aplikacije pa le njen naslov. Pika prikazuje svežo meritev s telefona. Čas in rezultat zadnje meritve sta na voljo tudi po prekinitvi povezave.

**Nastavitve → Katalog in kopije** sprejme datoteko, besedilo ali naslov JSON, ki je dosegljiv s telefona. Za skupni seznam izvozi datoteko in jo ponudi na svojem spletnem strežniku v omrežju Tailscale. Pred potrditvijo pregledaš razlike. Združevanje ohrani lokalne dodatke, priljubljene in temo. Popolna zamenjava prevzame uvoženi katalog. Ukaz za obnovo vrne kopijo pred zadnjim potrjenim uvozom. Ohrani stabilne ID-je v datoteki, tudi ko spremeniš ime ali URL aplikacije.

Lokalni release uporablja isti podpisni ključ kot lokalni v1.1.0. Za posodobitve neposredno nameščenega APK-ja uporabljaj isti ključ in ohrani njegovo zasebno varnostno kopijo. APK iz drugega okolja ali začasnega CI izvajalca ima lahko drug podpis.

## Lokalna gradnja (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

APK datoteki se ustvarita v:
- `app/build/outputs/apk/release/app-release.apk` (priporočeno za namestitev na telefon)
- `app/build/outputs/apk/debug/app-debug.apk`
