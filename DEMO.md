# Demo-draaiboek (6 minuten)

## Voorbereiding (vóór de demo)
1. Docker Desktop starten en de cluster opzetten zoals in de README (`docker build`, `kind create cluster`, `kind load`).
   Met 20 bots draaien er 28 JVM's: haal in `k8s.yaml` het commentaar weg bij de geheugenlimiet (`JAVA_TOOL_OPTIONS`) als de pc het zwaar heeft.
2. Altijd vers deployen, zodat alice en bob met dezelfde starttoestand beginnen:
   ```
   kubectl delete -f k8s.yaml --ignore-not-found
   kubectl apply -f k8s.yaml
   kubectl wait --for=condition=Ready pod --all --timeout=180s
   ```
3. Een halve minuut wachten: de fouten "partitie onbereikbaar" van tijdens het opstarten zijn dan voorbij.
4. Vier terminals openen en naast elkaar zetten:

   | Terminal | Commando | Toont |
   | --- | --- | --- |
   | 1 (groot) | `kubectl attach -it monitor` | het bord zoals de servers het zien |
   | 2 | `kubectl attach -it alice` | manuele client alice |
   | 3 | `kubectl attach -it bob` | manuele client bob |
   | 4 | `kubectl logs -f server-0` | wat één server logt |

**Belangrijk:** stuur vóór de demo nog geen berichten tussen alice en bob (zie stap 3 hieronder).

## Verloop

**0:00 – 0:45 · Probleem en opstelling**
- WhatsApp verbergt de inhoud, maar niet wie met wie praat (de *social graph*).
- Onze oplossing volgt de paper: iedereen schrijft naar een publiek bord, in willekeurige cellen.
- Opstelling: 3 partities × 2 replica's = 6 servers, 20 bots die automatisch chatten, alice, bob en de monitor.

**0:45 – 1:45 · Wat de server ziet (terminal 1 en 4)**
- De monitor toont 3 partities van elk 100 cellen. Berichten van de bots verschijnen op willekeurige plaatsen en verdwijnen weer zodra de ontvanger ze ophaalt.
- De twee replica's van een partitie zijn identiek.
- Terminal 4: de server logt alleen `add cel i` en `get cel i`, zonder namen en zonder inhoud. Opeenvolgende berichten van hetzelfde gesprek staan in willekeurige cellen, dus de server kan ze niet aan elkaar linken.

**1:45 – 3:15 · Asynchroon chatten (terminal 2 en 3)**

Dit moet het *eerste* bericht van alice naar bob zijn.
1. Bob gaat offline: `kubectl delete pod bob` (terminal 3).
2. Alice typt `bob ben je er?`. Op de monitor blijft er één `1` staan: het bericht wacht op het bord.
3. Bob komt terug: `kubectl apply -f k8s.yaml`, daarna `kubectl attach -it bob`. Het bericht verschijnt bij bob en verdwijnt van de monitor.
4. Nog een paar berichten heen en weer (`alice hoi!`). Elk bericht staat telkens in een andere cel, en de sleutel verandert na elk bericht (forward secrecy).

**3:15 – 4:30 · Replicatie (terminal 4, daarna 1)**
1. `kubectl delete pod server-0`.
2. Op de monitor staat `server-0` op `DOWN`, maar `server-1` (dezelfde partitie) werkt verder.
3. Alice en bob chatten gewoon door, en de bots ook.
4. Kubernetes herstart `server-0`. Die is leeg, maar wordt automatisch weer gebruikt voor nieuwe berichten.

**4:30 – 5:15 · DoS-bescherming (uitleggen, niet tonen)**
- Bij elke `add` moet de client een nonce meesturen waarvoor `SHA-256(i || v || t || nonce)` met 16 nulbits begint (Hashcash). Dat kost ±65 000 hashes per bericht.
- De server controleert dat met één hash. Eventueel `Crypto.validPow` tonen.

**5:15 – 6:00 · Samenvatting: vereisten → hoe we ze halen**

| Vereiste | Hoe |
| --- | --- |
| Confidentiality, integrity, authenticity | AES-GCM met een sleutel per kanaal |
| Unlinkability | elk bericht in een willekeurige cel, het bord ziet geen namen |
| Forward secrecy | `K := KDF(K)` na elk bericht |
| Availability | alleen wie de tag kent, kan verwijderen + replicatie |
| Schaalbaarheid | partitionering over 3 servers |

## Als er iets misloopt
- **alice en bob ontvangen elkaars berichten niet meer** (bv. omdat er al eerder berichten verstuurd waren): beide opnieuw starten, zodat ze weer dezelfde starttoestand hebben.
  ```
  kubectl delete pod alice bob
  kubectl apply -f k8s.yaml
  ```
- **De monitor is te breed voor het scherm:** de terminal maximaliseren of het lettertype verkleinen (een rij is ±130 tekens).
- **Loskoppelen van een `attach` zonder het programma te stoppen:** `Ctrl+P` gevolgd door `Ctrl+Q`.
