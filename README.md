# MyHub Android

Minimalističen, hiter Android Hub APK za **1-tap dostop** do osebnih PWA in spletnih aplikacij, ki tečejo na **TrueNAS** (Tailscale MagicDNS), **PC-ju** (Tailscale MagicDNS) ali **spletu / cPanelu** (`http://` in `https://`).

> **Pomembno:** Ko enkrat namestiš MyHub na telefon, ti za dodajanje, urejanje ali brisanje spletnih strani in portov **nikoli ni treba znova graditi APK-ja**. Vse urejaš neposredno na telefonu ali prek ene JSON datoteke.

---

## 1. Namestitev na telefon

1. Odpri zavihek **[Releases](https://github.com/PksOck/MyHUB/releases)** v tem repozitoriju in prenesi `MyHub-vX.Y.Z-release.apk` (priporočeno, ~1,9 MB).
2. Na Android telefonu odpri preneseno `.apk` datoteko in dovoli namestitev iz tega vira.
3. Ob prvem zagonu se naloži osnovna predloga aplikacij, ki jo lahko takoj urediš ali nadomestiš s svojimi povezavami.

> **Opomba glede posodobitev APK-ja:** Lokalno zgrajen APK in APK iz GitHub Actions uporabljata različen razvojni podpisni ključ. Če menjaš vir namestitve (npr. iz lokalnega APK na GitHub Release), v aplikaciji najprej izvozi katalog (*Nastavitve → Katalog in kopije → Izvozi*), odstrani staro namestitev, namesti novo in uvozi datoteko nazaj. Posodobitve iz istega vira (npr. GitHub Release → naslednji GitHub Release) se namestijo neposredno čez obstoječo aplikacijo brez izgube podatkov.

---

## 2. Kako ročno dodajaš strani (brez ponovnega buildanja APK-ja)

Na voljo imaš **tri načine** — izberi tistega, ki ti je v tistem trenutku najhitrejši:

### Način A: Hitro dodajanje neposredno na telefonu (10 sekund)
1. V zgornjem desnem kotu tapni **Nastavitve (`⚙`)** → **Dodaj novo aplikacijo**.
2. Vpiši **Ime aplikacije** (npr. `CentSmart`).
3. Izberi **Strežnik** (npr. *Domači TrueNAS*, *Razvojni PC* ali *Web*):
   - Če izbereš strežnik z nastavljenim MagicDNS imenom (npr. `truenas`), v polje za naslov vpišeš **samo port ali pot**, npr. `8082` ali `8082/skladisce` — MyHub sam sestavi `http://truenas:8082/skladisce`.
   - Lahko pa kadarkoli vpišeš tudi **celoten URL** (`https://moja-stran.si` ali `http://pc:5173`).
4. Izberi skupino (**Produkcija** ali **Razvoj**) in tapni **Shrani**.
5. MyHub v ozadju samodejno preveri dosegljivost in iz PWA manifesta ali favikone prenese pravo ikono aplikacije.

### Način B: Najprej dodaj svoj strežnik (za več aplikacij na istem PC-ju / TrueNAS-u)
1. Na vrhu preklopi na zavihek **Strežniki**.
2. Dodaj strežnik (npr. Ime: `Domači TrueNAS`, Vrsta: `TrueNAS`, DNS: `truenas` ali `truenas.<tailnet>.ts.net`).
3. Ko kasneje na ta strežnik dodaš novo Docker/web aplikacijo, jo v MyHubu dodaš v nekaj sekundah samo s številko porta. Na zavihku **Strežniki** nato na enem mestu vidiš vse aplikacije na tem strežniku in njihovo stanje.

### Način C: Urejanje na PC-ju in uvoz prek JSON (datoteka, odložišče ali URL)
Idealno, ko urejaš več povezav naenkrat ali želiš enak seznam na več telefonih:
1. Uredi JSON datoteko po vzorcu [apphub-config.example.json](apphub-config.example.json).
2. Odpri **Nastavitve (`⚙`) → Katalog in kopije** in izberi enega od treh virov:
   - **Uvoz iz datoteke** (izbereš `.json` na telefonu),
   - **Ročni JSON** (prilepiš besedilo in potrdiš),
   - **Sinhronizacija iz URL-ja** (npr. `http://truenas:8080/myhub.json`, dosegljivo prek Tailscale).
3. Pred shranjevanjem ti MyHub vedno pokaže **predogled razlik** (dodani, spremenjeni in odstranjeni vnosi):
   - **Združi (privzeto):** posodobi obstoječe in doda nove vnose, pri tem pa ohrani tvoje lokalne aplikacije, priljubljene in temo.
   - **Zamenjaj vse:** v celoti prevzame uvoženi katalog.
4. Če se zmotiš, z gumbom **Obnovi zadnjo kopijo** z enim tapom vrneš stanje pred zadnjim uvozom.

> **Namig za stabilne ID-je:** Pri urejanju JSON-a ohrani enak `id` (npr. `"centsmart-prod"`), tudi če spremeniš port ali URL — tako se bo samodejno posodobila tudi obstoječa pripeta bližnjica na domačem zaslonu telefona.

---

## 3. Vsakodnevna uporaba

- **1 tap na ikono:** takoj odpre aplikacijo prek **Chrome Custom Tabs** (ohrani Chrome prijave, gesla, piškotke in deluje za `http://` in `https://`). Odpiranje deluje tudi, če je pika trenutno rdeča.
- **Dolg pritisk na ikono:** odpre spodnji predal s podrobnostmi (celoten URL, čas zadnje meritve, natančen razlog morebitne napake) in ukazi:
  - **Pripni na zaslon** (ustvari 1-tap ikono neposredno na domačem zaslonu telefona — tudi za navadne `http://truenas:port` aplikacije),
  - **Priljubljena** (postavi aplikacijo na začetek njene skupine),
  - **Osveži**, **Uredi**, **Kopiraj URL**, **Premakni**, **Izbriši**.
- **Statusna pika na logotu:**
  - **Zelena pika:** vstopni URL se odziva (`HTTP 200–399` ali prijava `401/403`).
  - **Rdeča pika:** `HTTP 404`, `5xx`, zaprt port, časovna omejitev ali napaka TLS certifikata.
  - Samodejno preverjanje osveži meritve, starejše od 60 sekund, ter ob spremembi omrežja.
- **Iskanje (`🔍`):** hitro filtriranje po imenu ali `host:port` z ohranjenim ločenim prikazom *Produkcija* in *Razvoj*.
- **Tema videza:** v **Nastavitve (`⚙`)** lahko izbiraš med **Samodejno**, **Botanical Linen** (dnevna) in **Midnight Slate** (nočna).

---

## 4. Verzioniranje in izdaja nove različice na GitHubu

Projekt uporablja semantične oznake (`v1.0.0`, `v1.1.0`, `v1.2.0`, ...) in samodejni workflow [.github/workflows/build-apk.yml](.github/workflows/build-apk.yml):

1. V [app/build.gradle.kts](app/build.gradle.kts) povečaj `versionCode` (celo število, npr. `4`) in `versionName` (npr. `"1.3.0"`).
2. V [CHANGELOG.md](CHANGELOG.md) zapiši spremembe nove različice.
3. Naredi commit, ustvari Git oznako in jo potisni na GitHub:
   ```powershell
   git add -A
   git commit -m "Release v1.3.0"
   git tag -a v1.3.0 -m "MyHub v1.3.0"
   git push origin main --tags
   ```
4. GitHub Actions bo ob pushu oznake `v*` samodejno pognal unit teste, lint, zgradil `MyHub-v1.3.0-release.apk` in `MyHub-v1.3.0-debug.apk` ter ustvaril nov **GitHub Release** z datotekami za neposreden prenos.

---

## 5. Lokalna gradnja (Windows PowerShell)

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Zgrajeni datoteki:
- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/apk/debug/app-debug.apk`
