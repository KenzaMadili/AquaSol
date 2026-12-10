# Diagramme de routage - API Gateway (AQUA-128)

```mermaid
flowchart LR
    FE["Frontend React/Vite<br/>localhost:5173"] -->|"/api/..."| GW["API Gateway :8080<br/>JWT valide ? CORS, X-Request-Id"]

    GW -->|"POST /api/auth/login (public)<br/>/api/auth/**, /api/users/**"| US["User Service :8081"]
    GW -->|"/api/farms/**"| FS["Farm Service :8082"]
    GW -->|"/api/water/**"| WS["Water Service :8083"]
    GW -->|"/api/solar/**"| SXS["Solar Service :8085"]
    GW -->|"/api/weather/**"| WXS["Weather Service :8084"]
    GW -->|"/api/irrigation/**, /api/irrigations/**"| IRR["Irrigation Service :8088"]
    GW -->|"/api/dashboard"| DASH["Dashboard Service :8089"]
    GW -.->|"a venir : /api/alerts/**"| FUT["Notification Service"]

    SIM["Simulation Service<br/>(interne, non expose)"] -->|"RabbitMQ simulation.water"| WS
```

## Sequence : appel d'une route protegee

```mermaid
sequenceDiagram
    participant F as Frontend
    participant G as API Gateway
    participant S as Service (ex. Farm)

    F->>G: GET /api/farms (Authorization: Bearer JWT)
    G->>G: attribue / conserve X-Request-Id
    alt JWT absent, invalide ou expire
        G-->>F: 401 JSON (requestId)
    else JWT valide
        G->>S: GET /api/farms (meme JWT, meme X-Request-Id)
        S->>S: re-verifie le JWT, role, proprietaire
        alt Service disponible
            S-->>G: 200 / 403 / 404 / 409 ...
            G-->>F: reponse inchangee + X-Request-Id
        else Service injoignable / trop lent
            G-->>F: 503 / 504 JSON
        end
    end
```
