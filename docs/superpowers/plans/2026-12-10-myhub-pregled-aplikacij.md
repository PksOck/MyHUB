# MyHub – načrt nadgradnje kataloga aplikacij

Predlog za pregled, 10. december 2026. Izhodišče je Android v1.1.0, Git `4416768`. Obseg pregleda je lokalna izvorna koda. Naslovi iz začetne predloge so primeri. Dejanski katalog bo mogoče vnesti pozneje.

## Kako bi uporabljal MyHub

Na zaslonu **Aplikacije** se odpre znana mreža v temi Botanical Linen ali Midnight Slate. Dotik ikone takoj odpre njen URL. Z dolgim pritiskom prideš do urejanja, pripenjanja in podatkov o dosegu. Priljubljene so lahko prve znotraj svoje skupine, zato istoimenska produkcija in razvoj ostaneta razločljiva. Lupa odpre iskanje po imenu, okolju, strežniku ali naslovu. Rezultat iskanja izpiše okolje tudi takrat, ko ima samo en zadetek.

Na zaslonu **Strežniki** izbereš na primer Domači TrueNAS. Vidiš vse njemu pripisane aplikacije, okolje, vrata oziroma pot ter čas zadnjega preverjanja. Povzetek posebej šteje dosegljive, nedosegljive in nepreverjene naslove. Dotik vrstice odpre aplikacijo. Podrobnosti pokažejo razlog za neuspeh in omogočajo ponovni poskus samo za ta naslov. Gumb na vrhu preveri vse aplikacije izbranega strežnika. Nastavitve ostanejo v zgornjem desnem kotu.

Primer s predpostavljenimi podatki: na istem imenu MagicDNS se CentSmart odzove na vratih 8082, WareHub DEV pa na vratih 8081 vrne HTTP 503. Prvi dobi zeleno piko, drugi rdečo. Povzetek strežnika prikaže en dosegljiv naslov od dveh. Če telefon nima povezave, prikažemo skupno pojasnilo in čas prejšnje meritve. Tak dogodek sam po sebi ni meritev odpovedi obeh aplikacij.

## Izvedba po sklopih

| Sklop | Poseg v projekt | Preizkus za prevzem |
|---|---|---|
| 1. Katalog in prehod z v1 | V `HubModels.kt` in `HubRepository.kt` dodamo imenovane gostitelje s stabilnim ID, prikaznim imenom, vrsto in neobveznim privzetim imenom DNS za nove vnose. Vsaka aplikacija ohrani svoj ID in celoten zagonski URL z vrati, potjo in poizvedbo. Stare zapise združimo po vrsti in točnem imenu gostitelja, vrata upoštevamo pri posamezni aplikaciji. Različna imena iste naprave združi uporabnik. Zapise brez razpoznavnega gostitelja ohranimo za ročno razvrstitev. | Selitev obstoječega JSON in starega seznama v obliki polja ohrani vrstni red, temo, priljubljene, opombe, povezave in delovanje že pripetih bližnjic. Dva porta na istem imenu dasta enega gostitelja in dve aplikaciji. |
| 2. Aplikacije in Strežniki | Nadgradimo `HubScreen.kt`, `AppEditorDialog.kt` in `HubViewModel.kt`. Uporabimo obstoječa `favorite` in `filterApps`. Dodamo pogled gostitelja, iskanje in izbor gostitelja ob vnosu. Pri novem vnosu lahko po izbiri strežnika dopišeš samo vrata in pot ter pred shranjevanjem vidiš celoten URL. Na ozkem zaslonu ali pri veliki pisavi mreža zmanjša število stolpcev. | Katalog s 40 vzorčnimi vnosi. Iskanje POSESTVO loči DEV in PROD, priljubljena se prikaže samo enkrat. Ena aplikacija se z enim dotikom odpre tudi po neuspešnem preverjanju. Preverimo velik tekst, obe temi in glasovno oznako stanja. |
| 3. Dosegljivost s telefona | V `HealthChecker.kt` in `HubViewModel.kt` dodamo čas meritve, lokalno zadnjo meritev, izbiro obsega preverjanja in omejitev štirih sočasnih zahtev. Predlagana svežina je 60 sekund za samodejno osvežitev. Ročna osvežitev vedno poskusi znova. Staro meritev označimo v podrobnostih, na mreži ob zastaranju skrijemo piko do svežega rezultata. Sprememba URL razveljavi meritev. Pri neaktivnem VPN prikažemo namig za Tailscale, ko zasebni naslov ni dosegljiv. | HTTP 401/403 pomeni dosegljiv naslov z omejenim dostopom, HTTP 503 napako storitve. Ločimo DNS, TLS in časovno omejitev. Po vrnitvi v aplikacijo v roku 60 sekund ni podvojenega vala preverjanj. Po menjavi omrežja stare meritve izgubijo svežino. |
| 4. Uvoz in varnostna kopija | V `HubRepository.kt` in `JsonSyncDialog.kt` ločimo branje, primerjavo in potrditev zapisa. Uvoz iz datoteke ali izbranega URL pokaže dodane, spremenjene in manjkajoče vnose. Privzeto združujemo po stabilnem ID in ohranimo lokalne dodatke ter priljubljene. Popolna zamenjava ima lasten ukaz. Dodamo izvoz v datoteko in obnovo zadnje kopije. | Prekinjen prenos, neveljaven JSON, podvojeni ID in preklican predogled ohranijo trenutni katalog. Ponovni uvoz iste datoteke je brez podvajanja. Sprememba URL se pokaže pred potrditvijo, pripeta bližnjica nato odpre novi naslov. |
| 5. Izdaja | Pred gradnjo preverimo podpis nameščene oziroma prej distribuirane izdaje in strategijo naslednjih posodobitev. Trenutni `app/build.gradle.kts` podpisuje release z debug ključem. Preskus nadgradnje izvedemo na preskusni namestitvi s podatki v1.1.0. | Enotski in Compose testi, lint, sestavljen APK in preverjen podpis. Na Androidu preverimo nadgradnjo ter zagon iz obstoječe bližnjice. Ko so znani pravi naslovi, s telefona preizkusimo zasebni MagicDNS na Wi-Fi in mobilni povezavi ter javni spletni URL. |

## Koliko TrueNAS vključiti

Prvi uporabni APK združi sklope 1–3 in preverjanje izdaje. Deluje z ročno vnesenimi aplikacijami. Naslednja izdaja doda sklop 4. Katalog lahko nato urejaš na PC-ju in ga kot statično datoteko ponudiš prek svojega TrueNAS in Tailscale. Telefon prenese le objavljeni seznam. Ob izpadu vira še vedno odpre lokalni katalog in javne aplikacije.

Če kasneje želiš samodejno vključevanje novih storitev, naj objavo kataloga opravi postopek na strežniku iz izrecno označenih aplikacij. Javno ime, zagonski URL in okolje se določijo pri objavi, ker samo ime vsebnika ali notranja vrata ne določajo naslova za telefon. Za takšno razširitev najprej preverimo dejanski način objave na tvojem NAS-u. Stalno spremljanje razpoložljivosti in obvestila o izpadih bi potrebovala lasten vir meritev, ki deluje tudi ob zaprtem MyHubu.

## Preverjanje izvedbe v1.2.0

- Gradnja obeh APK-jev in 15 enotskih testov je uspela. Trije testi na emulatorju Android 15 pokrivajo povzetek za 40 aplikacij, vnos vrat in poti ter predogled, združevanje in obnovo kataloga na disku.
- Lokalni release v1.2.0 se je neposredno namestil prek v1.1.0. Primerjava konfiguracije je potrdila vseh sedem ID-jev, vrstni red in vsa prejšnja polja, vključno s spremenjenim URL-jem, opombo, priljubljeno aplikacijo in temo.
- Bližnjica CentSmart, pripeta pred nadgradnjo, je po nadgradnji sprožila brskalnik z novimi vrati 8123. Na release APK-ju sta bila preverjena iskanje produkcijskega in razvojnega vnosa ter seznam treh aplikacij na istem strežniku.
- Pri 160-odstotni pisavi in telefonu brez omrežja so ostali dostopni iskanje, aplikacije in pogled strežnikov. Mreža je prikazala nepreverjeno stanje in skupno obvestilo o povezavi.
- Android Lint je zaključil z 0 napakami, 36 opozorili in enim namigom. Lokalni release uporablja obstoječi razvojni podpis zaradi združljivosti z lokalno izdajo v1.1.0. Preizkus dejanskih aplikacij prek uporabnikovega omrežja Tailscale je odvisen od njihovih URL-jev.
