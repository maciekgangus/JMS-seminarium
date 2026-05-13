# JMS Demo — Apache ActiveMQ Artemis

Demonstracja asynchronicznego przepływu wiadomości JMS dla celów prezentacji akademickiej.

## Uruchomienie

```bash
docker compose up --build
```

Aplikacja: http://localhost:8080  
Panel ActiveMQ: http://localhost:8161 (artemis/artemis)

## Architektura

```
Przeglądarka
    │
    │ HTTP POST /send?msg=...
    ▼
SendServlet          ← producent JMS, zwraca 202 natychmiast
    │
    │ JMS send() — nieblokujące
    ▼
ActiveMQ Artemis     ← broker, kolejka "notifications"
    │
    │ push — asynchronicznie
    ▼
NotificationConsumer ← MessageListener.onMessage()
    │
    ▼
NotificationStore    ← ConcurrentLinkedDeque, max 50
    │
    │ HTTP GET /events (polling co 1 s)
    ▼
Przeglądarka         ← wyświetla wiadomości
```

## Co pokazuje każdy komponent

| Komponent | Rola JMS | Co warto omówić |
|-----------|----------|----------------|
| **SendServlet** | Producent — `JMSContext.createProducer().send()` | `send()` jest nieblokujące; HTTP 202 wraca zanim konsument odczyta wiadomość |
| **ActiveMQ Artemis** | Broker — kolejka `notifications` (Point-to-Point) | Queue vs Topic; broker przechowuje wiadomość jeśli konsument chwilowo niedostępny |
| **NotificationConsumer** | Konsument — `MessageListener.onMessage()` | Wołany asynchronicznie w osobnym wątku przez Artemis; `AUTO_ACKNOWLEDGE` |
| **AppContextListener** | Zarządzanie cyklem życia JMS | `@WebListener` startuje/zatrzymuje konsumenta razem z aplikacją |
| **EventsServlet** | Eksport danych | Brak kodu JMS; odczyt z `ConcurrentLinkedDeque` jest thread-safe |
| **StatusServlet** | Health-check | Krótkotrwałe połączenie testowe sprawdza TCP + autentykację |

## Kluczowy moment asynchroniczności

```
HTTP POST → 202 Accepted   ← (HTTP wraca natychmiast, JMS zaczyna)
     ↓ (broker przechowuje)
  onMessage()              ← (wołany asynchronicznie, osobny wątek)
     ↓
  /events polling          ← (pojawia się przy kolejnym odświeżeniu co ~1 s)
```

Polling co 1 sekundę sprawia że opóźnienie jest zawsze zauważalne na żywo — to sedno demonstracji.

## Stack

| Technologia | Wersja | Rola |
|------------|--------|------|
| Java | 17 | Backend |
| Jakarta Servlet API | 6.0 | Serwlety HTTP |
| Tomcat | 10.1 | Serwer aplikacji |
| Apache ActiveMQ Artemis | 2.31.2 | Broker JMS |
| Jackson | 2.17 | Serializacja JSON |
| Docker Compose | — | Orkiestracja |

## Komentarze w kodzie

Każdy kluczowy fragment kodu JMS jest opatrzony komentarzem `// [JMS] ...` wyjaśniającym:
- co robi dana klasa/metoda z perspektywy JMS
- dlaczego tak a nie inaczej (Queue vs Topic, AUTO_ACKNOWLEDGE, itp.)
- co dzieje się "pod spodem" (np. że send() jest nieblokujące)
