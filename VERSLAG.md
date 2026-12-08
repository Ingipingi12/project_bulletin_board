# Verslag – Privacy-Friendly Public Bulletin Board

**Groep:** Amparo Walter en Ingo Hofkens

**Code:** https://github.com/Ingipingi12/project_bulletin_board

## 1. Ontwerpbeslissingen en uitbreidingen

**Protocol.** We implementeren het protocol uit sectie 5 van de paper. De RMI-interface heeft enkel `add(i, v, t)` en `get(i, b)` (plus `cellSizes()` voor de monitor). Een server bewaart per cel een map van `hex(B(tag))` naar ciphertext. Een kanaal heeft toestand `(K, idx, tag)`. `send` kiest een willekeurige volgende `idx'` (0..299) en `tag'` (32 random bytes), versleutelt `idx' || tag' || m` en schrijft dat weg onder `B(tag)`. Daarna geldt `K := KDF(K)`. Bidirectioneel chatten gebeurt met twee onafhankelijke kanalen per contact.

**Cryptografie (JCA).** We gebruiken AES-256-GCM met een random IV van 12 bytes als authenticated encryption. Een gefaalde GCM-controle geeft `null`. `KDF` is HMAC-SHA256(K, "kdf"), dus één HKDF-expand-stap. `B` is SHA-256.

**Setup.** De paper laat de initiële sleuteluitwisseling bewust buiten scoop. Daarom leiden beide partijen de starttoestand af uit een vooraf gedeeld geheim en hun twee namen.

**Partitionering.** Het bord bestaat uit N = 300 cellen en is opgedeeld in P = 3 partities en vormen aaneengesloten chunks. Cel `i` hoort bij partitie `i·P/N`. Partitie 0 bevat dus de cellen 0–99, partitie 1 de cellen 100–199 en partitie 2 de cellen 200–299. De *client* berekent zelf welke server hij moet aanspreken. Servers kennen elkaar niet en er is geen proxy. Dat betekent geen extra hop, geen single point of failure en geen coördinatie tussen servers.

**Server replication.** Elke partitie draait op 2 servers. De client schrijft bij `add` naar alle replica's en vraagt bij `get` aan alle replica's, zodat een bericht ook overal verwijderd wordt. Zolang er één replica per partitie draait, blijft het systeem werken. Een onbereikbare replica wordt vergeten en bij de volgende oproep opnieuw opgezocht. Een herstartte server doet dus automatisch weer mee. Ook hier is geen coördinatie tussen servers nodig.

**DoS-bescherming door Hashcash.** Iedereen mag in elke cel schrijven, dus een aanvaller kan het bord volspammen (paper sectie 5.6). Daarom moet de client bij elke `add` een nonce meesturen waarvoor `SHA-256(i || v || t || nonce)` met 16 nulbits begint. Dat kost de client gemiddeld 2^16 ≈ 65 000 hashes, terwijl de server het met één hash controleert. Omdat `i`, `v` en `t` mee in de hash zitten, is een nonce niet herbruikbaar voor een ander bericht.

**Deployment en visualisatie.** We gebruiken één Docker-image voor alle rollen. In Kubernetes draaien de servers als StatefulSet achter een headless Service, zodat ze stabiele DNS-namen hebben (`server-n.server`) die ook als `java.rmi.server.hostname` dienen. We hebben ook 20 bots, de manuele clients Alice en Bob, en een monitor. Die toont elke seconde per partitie en replica hoeveel berichten in elke cel staan. Dit is wat de server en dus een aanvaller exact zien.

## 2. SWOT-analyse

### Strengths
- **Metadata blijft verborgen voor de server.** Elk bericht staat in een willekeurige cel onder een gehashte tag en opeenvolgende berichten van hetzelfde gesprek zijn voor de server onlinkbaar. De monitor en de serverlogs tonen dat. Er zijn alleen celnummers en geen namen.
- **Sterke cryptografische garanties met standaardbouwstenen.** AES-GCM geeft confidentiality, integrity en authenticity. KDF geeft forward secrecy. Alleen degene die de pre-image van de tag kent, kan een bericht verwijderen.
- **Asynchroon en efficiënt.** De ontvanger hoeft niet online te zijn. `send` en `receive` vergen elk één bewerking op het bord.
- **Schaalbaar en fouttolerant zonder coördinatie.** Partities en replica's zijn onafhankelijke, identieke servers. We hebben getest dat berichten blijven aankomen als een replica gestopt of herstart wordt.

### Weaknesses
- **Geen mix network en geen TLS.** De paper veronderstelt dat clients via een mix network en een beveiligd kanaal met het bord praten. Bij ons ziet de server het (pod-)IP-adres van elke `add` en `get`, en de RMI-verbinding is onversleuteld. Wie het netwerk afluistert, ziet dus de tag in een `get` en kan een bericht dat nog wacht vóór de ontvanger ophalen en zo verwijderen. Unlinkability geldt bij ons dus alleen ten opzichte van wat er *op het bord* staat, niet van de netwerkverbindingen.
- **Vereenvoudigde setup.** De starttoestand volgt uit een gedeeld geheim en de namen. Wie de code en de namen kent, kan het eerste bericht decrypteren en zo het volledige gesprek volgen. Voor de demo is dit aanvaardbaar, in productie niet.
- **Toestand is niet persistent.** Servers bewaren alles in het geheugen: als beide replica's van een partitie tegelijk uitvallen, zijn de wachtende berichten verloren. Clients bewaren hun `(K, idx, tag)` ook niet. Na een herstart zoekt een client op de verkeerde plaats en raakt het kanaal uit sync (paper sectie 5.4).
- **Beperkte replicatie.** Een replica die enkel *onbereikbaar* was (netwerkprobleem, geen crash) houdt berichten bij die de ontvanger intussen bij de andere replica ophaalde. Die worden nooit meer verwijderd.
- **Vaste grootte.** N en het aantal partities liggen vast vanaf het begin, er is geen partition scaling.

### Opportunities
- **Mix network en TLS toevoegen.** RMI ondersteunt `SslRMIClientSocketFactory`, dus TLS is een kleine stap. Een mix network tussen client en bord maakt de unlinkability-garanties uit de paper echt waar.
- **Realistische setup.** Een QR-code of NFC-initialisatie met een X25519-sleuteluitwisseling, gecontroleerd via fingerprints, in plaats van het gedeelde geheim.
- **Herstel van corrupte toestand.** Een hash over de lokale toestand bewaren om corruptie te detecteren, en via het omgekeerde kanaal een resynchronisatie vragen (paper sectie 5.4 en 7.1).
- **Partition scaling.** Zoals in paper sectie 5.5: nieuwe schrijfopdrachten naar een groter bord sturen, en het oude bord opheffen zodra het aantal geslaagde `add`s min `get`s nul is.

### Threats
- **Actieve aanval (paper sectie 9).** Een aanvaller die al het andere verkeer blokkeert en samenwerkt met de server, ziet welke cel door een `add` én een `get` wordt aangesproken. Zo bevestigt hij dat twee gebruikers communiceren.
- **Kleine anonimiteitsset.** Met weinig gebruikers zijn `add` en `get` makkelijk in de tijd aan elkaar te koppelen.
- **Partitionering lekt informatie.** Ze toont welke server aangesproken wordt, en dat verkleint de anonimiteitsset per partitie (paper sectie 5.5).
- **DoS blijft mogelijk.** Hashcash maakt spammen moeilijker en duurder maar niet onmogelijk. Een aanvaller met veel rekenkracht of veel clients, kan het bord nog altijd vullen. Legitieme clients op zwakke toestellen betalen dezelfde prijs.
- **Gecompromitteerd toestel.** Wie een toestel overneemt, kan alle *toekomstige* berichten van die gebruiker lezen en vervalsen. Forward secrecy beschermt enkel het verleden.
- **De beheerder kan gedwongen worden mee te werken.** Een hostingprovider kan wettelijk verplicht worden om toegangslogs af te geven. Zonder een mix network is dat een risico.
