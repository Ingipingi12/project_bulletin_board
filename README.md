# Privacy-Friendly Bulletin Board

Asynchroon berichtensysteem volgens de paper van Hoepman (*Privately (and Unlinkably) Exchanging Messages Using a Public Bulletin Board*, WPES '15).
Clients wisselen berichten uit via een publiek bord zonder dat de server kan zien wie met wie praat.
Gebouwd met Java RMI en JCA, gedeployed met Docker en Kubernetes.

## Werking
- Het bord bestaat uit `N = 300` cellen. Elke cel bevat paren `<v, t>`: de ciphertext `v` en de gehashte tag `t = B(tag)`.
- `add(i, v, t)` legt een bericht in cel `i`. `get(i, tag)` geeft het bericht terug en verwijdert het, maar alleen als je de pre-image `tag` kent.
- Twee contacten hebben per richting een kanaal met toestand `(K, idx, tag)`. Bij elk bericht:
  1. kiest de zender een willekeurige volgende `idx'` en `tag'` en versleutelt `idx' || tag' || m` met AES-GCM;
  2. schrijft hij dat naar de huidige `idx` met `B(tag)`;
  3. leiden zender en ontvanger een nieuwe sleutel af met `K := KDF(K)` (forward secrecy).
- Zo staat elk bericht in een willekeurige cel en kan de server opeenvolgende berichten niet aan elkaar linken.
- De starttoestand van een kanaal wordt afgeleid uit een vooraf gedeelde geheime string en de twee namen. Die string vervangt de out-of-band "bump" uit de paper.

## Opbouw (`src/`)
| Bestand | Rol |
| --- | --- |
| `BulletinBoard.java` | RMI-interface met `add`, `get` en `cellSizes` (voor de monitor) |
| `Server.java` | Eén server: bewaart cellen in het geheugen en controleert de proof-of-work |
| `Board.java` | Client-kant: kiest de juiste partitie en spreekt alle replica's aan |
| `Channel.java` | Eén unidirectioneel kanaal: `setup`, `send` en `receive` uit de paper |
| `Crypto.java` | AES-GCM, KDF (HMAC-SHA256), hash `B` (SHA-256) en proof-of-work |
| `Client.java` | Client met 2 kanalen per contact; `main` is de manuele client |
| `Bot.java` | Geautomatiseerde client die met alle andere bots chat |
| `Monitor.java` | Visualisatie: toont elke seconde per partitie en replica hoeveel berichten in elke cel staan, of `DOWN` |

## Visualisatie
De monitor toont wat de servers (en dus een aanvaller met toegang tot het publieke bord) zien: enkel cellen met versleutelde berichten, geen namen.
Je ziet berichten op willekeurige plaatsen verschijnen en weer verdwijnen, de replica's van een partitie lopen gelijk, en een gestopte server staat als `DOWN`.

## Uitbreidingen
- **Partitionering (verplicht):** de cellen worden in even grote chunks over de partities verdeeld. Cel `i` hoort bij partitie `i * aantalPartities / N`.
- **Server replication:** elke partitie draait op 2 servers. `add` schrijft naar alle replica's en `get` haalt bij alle replica's op, zodat het bericht ook overal verwijderd wordt. Zolang één replica per partitie leeft, blijft alles werken. Een herstarte server wordt automatisch opnieuw gebruikt.
- **DoS-bescherming (Hashcash):** bij elke `add` stuurt de client een nonce mee waarvoor `SHA-256(i || v || t || nonce)` met 16 nulbits begint. De server weigert een `add` zonder geldige nonce. Eén bericht kost de client zo'n 65 000 hashes, wat massaal spammen duur maakt.

Configuratie via de omgevingsvariabele `SERVERS`: `;` scheidt partities en `,` scheidt replica's,
bv. `s0:1099,s1:1099;s2:1099,s3:1099;s4:1099,s5:1099`.

## Draaien met Kubernetes (kind)
```
docker build -t bulletin-board .
kind create cluster --name bulletin
kind load docker-image bulletin-board --name bulletin
kubectl apply -f k8s.yaml
```
Dat start 6 servers (3 partities × 2 replica's), 20 bots, de manuele clients `alice` en `bob` en de `monitor`.

Elke JVM neemt standaard tot een kwart van het geheugen van Docker. Wordt de pc te zwaar belast, haal dan in `k8s.yaml` het commentaar weg bij `JAVA_TOOL_OPTIONS` (`-Xmx64m`) onder elke `env:`.

```
kubectl attach -it monitor    # visualisatie van het bord (Ctrl+P Ctrl+Q om los te koppelen)
kubectl attach -it alice      # typ: bob hallo
kubectl attach -it bob        # typ: alice hoi
kubectl logs -f server-0      # add/get per cel
kubectl logs -f bot-3         # ontvangen berichten
kubectl delete pod server-0   # demo replicatie: berichten komen nog altijd aan
```
Na een codewijziging: opnieuw `docker build` en `kind load ...`, daarna `kubectl delete -f k8s.yaml` en `kubectl apply -f k8s.yaml`.

Het volledige demoscenario staat in [DEMO.md](DEMO.md).

## Lokaal draaien (zonder Docker)
Compileren en daarna elke server in een eigen terminal starten (hier 2 partities × 2 replica's):
```
javac -d out src/*.java
java -cp out Server 1099
java -cp out Server 1100
java -cp out Server 1101
java -cp out Server 1102
```
Clients, bots en de monitor elk in een eigen terminal. `SERVERS` geldt alleen in de terminal waar je het instelt, dus zet het in **elke** terminal opnieuw:
```
$env:SERVERS="localhost:1099,localhost:1100;localhost:1101,localhost:1102"
java -cp out Monitor
java -cp out Client alice bob
java -cp out Client bob alice
java -cp out Bot bot-0 2
java -cp out Bot bot-1 2
```
Wordt alice of bob herstart, start dan beide opnieuw: ze beginnen allebei weer vanaf dezelfde starttoestand.
