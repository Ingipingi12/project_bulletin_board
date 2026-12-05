# Privacy-Friendly Bulletin Board

Java RMI + JCA, gedeployed met Docker en Kubernetes.

## Bestanden (`src/`)
| Bestand | Rol |
| --- | --- |
| `BulletinBoard.java` | RMI-interface: `add(i, v, t)` en `get(i, b)` |
| `Server.java` | Eén partitie van het bord (cellen met `<v, t>`-paren) |
| `Board.java` | Client-kant: verdeelt de `N = 300` cellen in chunks over de servers (index → server) |
| `Crypto.java` | AES-GCM (authenticated encryption), HMAC-SHA256 (KDF), SHA-256 (hash `B`) |
| `Channel.java` | Eén unidirectioneel kanaal: `setup`, `send`, `receive` uit de paper |
| `Client.java` | Client met 2 kanalen per contact; `main` = manuele client |
| `Bot.java` | Geautomatiseerde client die met alle andere bots chat |

## Draaien met Kubernetes (kind)
```
docker build -t bulletin-board .
kind create cluster --name bulletin
kind load docker-image bulletin-board --name bulletin
kubectl apply -f k8s.yaml
```
Dat start 3 servers, 20 bots en de manuele clients `alice` en `bob`.
Na een codewijziging: opnieuw `docker build` + `kind load ...`, daarna `kubectl delete -f k8s.yaml` en `kubectl apply -f k8s.yaml`.

Chatten (in twee terminals):
```
kubectl attach -it alice      # typ: bob hallo
kubectl attach -it bob        # typ: alice hoi
```
Bekijken wat er gebeurt:
```
kubectl logs -f server-0      # add/get per cel (cellen 0-99)
kubectl logs -f bot-3         # ontvangen berichten
```
Opruimen: `kubectl delete -f k8s.yaml`

## Lokaal draaien (zonder Docker)
```
javac -d out src/*.java
java -cp out Server 1099
java -cp out Server 1100
java -cp out Server 1101
$env:SERVERS="localhost:1099,localhost:1100,localhost:1101"
java -cp out Client alice bob
java -cp out Client bob alice
```
