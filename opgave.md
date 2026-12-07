# Projectopgave: Privacy-Friendly Public Bulletin Board (Gedistribueerde Systemen)

Het doel van dit project is het implementeren van een privacyvriendelijk, asynchroon berichtensysteem (client + server) op basis van een publiek bulletin board, gebaseerd op de paper *"Privately (and Unlinkably) Exchanging Messages Using a Public Bulletin Board"* van Jaap-Henk Hoepman (WPES '15).

---

## 1. Achtergrond & Doelstellingen

Klassieke end-to-end versleutelde chatapps (zoals WhatsApp) verbergen de inhoud van berichten, maar lekken metadata (wie praat met wie en wanneer), waardoor de serviceprovider of een aanvaller de *social graph* kan reconstrueren. Een volledig peer-to-peer model is onpraktisch voor mobiele toestellen (geen vast IP, firewalls, vaak offline). Dit project lost dit op met een gecentraliseerd (en gepartitioneerd) publiek bulletin board dat asynchrone communicatie mogelijk maakt zonder de social graph prijs te geven.

### Veiligheids- en privacyvereisten
* **Confidentiality:** Alleen zender (Alice) en ontvanger (Bob) kunnen bericht $m$ lezen.
* **Integrity:** Een ontvangen bericht is ongewijzigd en effectief verstuurd door een contact.
* **Authenticity:** Alice is zeker dat alleen Bob $m$ ontvangt; Bob is zeker dat Alice de afzender is.
* **Unlinkability of events:** Een aanvaller kan twee verschillende `send`- en/of `receive`-events niet aan elkaar linken (behalve de `write` en bijhorende `get` van éénzelfde bericht op dezelfde cel). Dit voorkomt het linken van opeenvolgende berichten of gesprekken.
* **Unlinkability of relationships:** Twee gebruikers kunnen niet achterhalen of ze een gemeenschappelijk contact delen.
* **Forward secrecy:** Als een toestel gecompromitteerd raakt, kan de aanvaller geen oude berichten ontsleutelen en geen contacten traceren; enkel toekomstige berichten lopen gevaar.
* **Availability:** Verzonden berichten moeten uiteindelijk afgeleverd kunnen worden (alleen de beoogde ontvanger kan een bericht verwijderen).

### Systeem- en dreigingsmodel (uit de paper)
* **Server:** *Honest-but-curious* (voert het protocol correct uit, maar probeert zoveel mogelijk af te leiden uit de toegangspatronen).
* **Clients:** Draaien op vertrouwde toestellen.
* **Netwerk (theoretische aanname):** In de paper verbinden clients via een mix-netwerk en een beveiligd kanaal met de server zodat IP-adressen niet lekken.

---

## 2. Protocol & Cryptografische Specificatie

### Cryptografische primitieven
* **Authenticated Encryption:** $\{[m \parallel idx \parallel tag]\}_{AB}$ met symmetrische sleutel $K_{AB}$ (garandeert confidentialiteit, integriteit en authenticiteit). De inverse operatie is $open_{AB}(u)$, die de plaintext teruggeeft of $\perp$ bij falen/manipulatie.
* **Key Derivation Function:** $KDF(\cdot): \mathcal{K} \rightarrow \mathcal{K}$. Leidt na elk bericht een nieuwe sleutel af zodat de oude sleutel niet te reconstrueren is (*perfect forward secrecy*).
* **Cryptografische hashfunctie:** $\mathcal{B}(\cdot): T \rightarrow T$. Voorkomt dat kwaadwilligen willekeurige berichten kunnen verwijderen; enkel wie de pre-image $b$ (de tag) kent, kan een bericht ophalen en wissen.

### Datastructuur & Operaties op het Bulletin Board (Server)
Het bulletin board $B[]$ is een array van $n$ cellen, geïndexeerd modulo $n$. Elke cel $B[i]$ bevat een set van $\langle v, t \rangle$-paren (waarde/ciphertext $v$ en gehashte tag $t$). Initieel zijn alle cellen leeg ($\emptyset$).

* **`add(i, v, t)`** (in de pseudocode ook `write` genoemd): Voegt het paar $\langle v, t \rangle$ toe aan cel $i$: $B[i] := B[i] \cup \{\langle v, t \rangle\}$.
* **`get(i, b)`**: Berekent $t = \mathcal{B}(b)$. Indien er een $\langle v, t \rangle \in B[i]$ bestaat, retourneert de server $v$ en verwijdert $\langle v, t \rangle$ uit $B[i]$. Zo niet, retourneert de server $\perp$ en blijft $B[i]$ ongewijzigd.

### Client-protocollen
Bidirectionele communicatie werkt door twee volledig onafhankelijke unidirectionele kanalen parallel te draaien: één voor $A \rightarrow B$ en één voor $B \rightarrow A$.

1. **Initialisatie (`setup_AB`):**
   Alice en Bob wisselen initieel (out-of-band, bv. via "bump" of gedeelde configuratie) de starttoestand uit voor beide richtingen:
   * Kanaal $A \rightarrow B$: $(K_{AB}, idx_{AB}, tag_{AB})$
   * Kanaal $B \rightarrow A$: $(K_{BA}, idx_{BA}, tag_{BA})$

2. **Verzenden (`send_AB(m)`):**
   Alice kiest voor het *volgende* bericht al een willekeurige cel-index en tag, en stuurt die mee (piggybacking) in het huidige bericht:

   ```text
   function send_AB(m):
       idx' in_R {0, ..., n-1}          // willekeurige volgende cel
       tag' in_R T                      // willekeurige volgende tag (pre-image)
       u := {[ m || idx' || tag' ]}_AB  // authenticated encryption met K_AB
       write(idx_AB, u, B(tag_AB))      // schrijf naar huidige cel met gehashte tag
       (idx_AB, tag_AB) := (idx', tag') // update lokale staat naar volgende locatie
       K_AB := KDF(K_AB)                // leid nieuwe sleutel af en wis oude sleutel
   ```

3. **Ontvangen (`receive_AB()`):**
   Bob pollt het bulletin board op de afgesproken index met de pre-image tag:

   ```text
   function receive_AB():
       u := get(idx_AB, tag_AB)
       if u != bottom AND (m || idx' || tag') := open_AB(u) is successful:
           (idx_AB, tag_AB) := (idx', tag') // update naar volgende locatie
           K_AB := KDF(K_AB)                // leid nieuwe sleutel af en wis oude sleutel
           return m
       else:
           return bottom
   ```

---

## 3. Technische Vereisten & Verplichte Functionaliteit

* **Applicatie:** Volledige Client + Server implementatie van het Privacy-Friendly Bulletin Board.
* **Communicatietechnologie:** Java RMI.
* **Cryptografie:** Java JCA/JCE (voor authenticated encryption zoals AES-GCM, KDF zoals HKDF/SHA-256, en de hashfunctie $\mathcal{B}$).
* **Deployment:** Docker en Kubernetes.
* **Verplichte uitbreiding (MANDATORY):** Schaalbaarheid verhogen door het **partitioneren van het bulletin board in chunks** over meerdere servers. De index bepaalt welke server/partitie aangesproken wordt voor `add` en `get`.

---

## 4. Mogelijke Extra Uitbreidingen (Advanced Features)

De opgave somt onderstaande optionele uitbreidingen op (deels ook beschreven in de paper) om de volledigheid en creativiteit te verhogen:

* **Server replication:** Replicatie van partities voor fouttolerantie en hoge beschikbaarheid.
* **Recoverability of corrupted states:** Ondersteuning voor herstel van gecorrumpeerde staat op een server of client (in de paper: lokale state hashen om corruptie te detecteren; via het omgekeerde kanaal resynchronisatie aanvragen).
* **Load balancing:** Verdeling van verkeer over servers/replica's.
* **Partition scaling:** Dynamisch schalen van het aantal partities of de grootte $n$ van het bulletin board (in de paper: een nieuw bord aanmaken voor nieuwe writes, oude bord nog één keer checken bij reads tot teller $c = \text{writes} - \text{gets} = 0$).
* **Tackling Denial-of-Service (DoS) attacks:** Voorkomen dat aanvallers cellen volspammen (in de paper: proof-of-work puzzels zoals Hashcash, microbetalingen, of anonieme *send-coins* waarbij een client een munt uitgeeft bij `send` en een nieuwe krijgt bij `receive`).
* **Group chat:** Groepscommunicatie ondersteunen (in de paper: een gedeelde startstaat $(K, idx, tag)$ met een *reference counter* op de tuple op het bulletin board die pas gewist wordt wanneer alle groepsleden het bericht hebben opgehaald).

---

## 5. Minimale Demo-Setup

* Elke server en client draait als een **Docker container** (gedeployed via Kubernetes).
* **Minimaal 3 servers** (partities).
* **Minimaal 20 geautomatiseerde clients** die automatisch met elkaar chatten.
* **Minimaal 2 manuele clients** voor demodoeleinden (deze mogen eventueel buiten Docker draaien indien nodig).
* *Opmerking:* Dit is de minimale setup; extra instanties of componenten (bv. visualisatie/dashboard, proxy, replica's) mogen toegevoegd worden.

---

## 6. Oplevering, Deadlines & Evaluatie

### Oplevering (Deadline: 8 december 2026)
* **Code:** Indienen via GitHub.
* **Rapport (maximaal 2 pagina's):**
  * Relevante ontwerpbeslissingen (+ gekozen uitbreidingen): ~0,5 pagina.
  * Gedetailleerde SWOT-analyse: ~1,5 pagina.
  * Link naar de GitHub-repository.

### Mondelinge evaluatie (Datum: 14 december 2026)
* Demonstratie van de applicatie (6 min).
* 4 vragen over genomen ontwerpbeslissingen en inzichten aan elke student afzonderlijk (12 min).
* 1 code sample per student waarover vragen worden gesteld (7 min).

### Evaluatiecriteria

| Criterium | Gewicht | Type |
| :--- | :---: | :--- |
| Volledigheid en creativiteit van de technologische oplevering | 40% | Groep |
| Demonstratie en visualisatie van het systeem | 20% | Groep |
| Beantwoorden van vragen rond genomen ontwerpbeslissingen | 20% | Individueel |
| Beantwoorden van vraag rond code sample | 20% | Individueel |

*Let op:* Wie op de individuele vragen niet kan antwoorden, kan niet slagen voor dit project.