# Zgodovina različic (Changelog)

Vse pomembnejše spremembe aplikacije **MyHub Android** so zabeležene tukaj. Projekt sledi semantičnemu verzioniranju (`vMAJOR.MINOR.PATCH`).

## [v1.2.0] - 2026-12-10
### Dodano
- **Zavihek Strežniki:** združevanje aplikacij po imenovanih strežnikih (npr. *Domači TrueNAS*, *Razvojni PC*, *Web*) z možnostjo dodajanja novih aplikacij samo s številko porta ali potjo (npr. `8082/skladisce`).
- **Iskanje in priljubljene:** hitro iskanje po imenu/URL-ju na glavnem zaslonu in pripenjanje priljubljenih na vrh skupine.
- **Zanesljivejša dosegljivost:** čas zadnje meritve, 60-sekundna svežina samodejnega preverjanja, osveževanje posamezne aplikacije ali celotnega strežnika ter enotno obvestilo, kadar je telefon brez povezave.
- **Varni uvoz in varnostne kopije:** predogled razlik (dodano / spremenjeno / odstranjeno) pred potrditvijo uvoza iz datoteke, besedila ali URL-ja, privzeto združevanje brez izgube lokalnih vnosov, izvoz v datoteko ter obnova zadnje kopije.
- **Samodejne GitHub izdaje:** ob pushu oznake `v*` GitHub Actions samodejno objavi GitHub Release s podpisanimi APK-ji in `SHA256SUMS.txt`.

## [v1.1.0] - 2026-11-21
### Spremenjeno
- Preimenovanje aplikacije v **MyHub** in nova prilagodljiva ikona zaganjalnika.
- Prenovljena minimalistična grafična podoba: **Botanical Linen** (dnevna) in **Midnight Slate** (nočna) z vgrajenimi pisavami **Newsreader**, **DM Sans** in **IBM Plex Mono** (polna podpora za `č, š, ž`).
- 4-stolpčna mreža aplikacij brez odvečnih filtrov; status prikazan izključno kot čista ploska zelena ali rdeča pika na vogalu logotipa.
- **Samodejni prevzem PWA ikon** (`manifest.webmanifest` / `manifest.json`, `apple-touch-icon`, `favicon`) z lokalnim predpomnilnikom po posameznem `host:port` in čistim tipografskim monogramom kot fallback.
- Strožje preverjanje dosegljivosti (`404` in napake TLS certifikata ne svetijo več zeleno).

## [v1.0.0] - 2026-11-21
### Dodano
- Začetna različica Android Hub APK (Kotlin + Jetpack Compose) za dostop do aplikacij prek Tailscale MagicDNS (`PC` / `TrueNAS`) in `http`/`https` Web naslovov.
- Zagon prek Chrome Custom Tabs, pripete bližnjice na domačem zaslonu in osnovni JSON uvoz/izvoz.
