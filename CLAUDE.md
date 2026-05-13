# JMS Demo — instrukcja dla agenta

## Cel projektu
Aplikacja demonstracyjna JMS na potrzeby prezentacji akademickiej.
Pokazuje przepływ wiadomości: HTTP POST → Servlet → ActiveMQ → MessageListener → HTTP GET.

## Stack
- Java 17, Jakarta Servlet API 6.0, Tomcat 10.1
- Apache ActiveMQ Artemis 2.31.2 (klient: artemis-jms-client)
- Jackson do JSON, czysty HTML/CSS/JS (zero frameworków)
- Docker Compose

## Struktura pakietów Java
Cały kod Java w: `src/main/java/pl/demo/jms/`
- `SendServlet.java`         — @WebServlet("/send"), obsługuje POST
- `EventsServlet.java`       — @WebServlet("/events"), zwraca JSON z listą wiadomości
- `StatusServlet.java`       — @WebServlet("/status"), health check brokera
- `AppContextListener.java`  — @WebListener, startuje i zatrzymuje MessageListener
- `NotificationConsumer.java`— implementuje MessageListener, onMessage()
- `model/Notification.java`  — POJO: id, message, sentAt, receivedAt

## Konfiguracja połączenia JMS
URL brokera pochodzi ze zmiennej środowiskowej:
System.getenv("ACTIVEMQ_URL")  — fallback: "tcp://localhost:61616"
System.getenv("ACTIVEMQ_USER") — fallback: "artemis"
System.getenv("ACTIVEMQ_PASSWORD") — fallback: "artemis"

Używamy: new ActiveMQConnectionFactory(url)
NIE używamy JNDI — bezpośrednia inicjalizacja przez konstruktor.

## Przechowywanie wiadomości
Statyczna `ConcurrentLinkedDeque<Notification>` w klasie `NotificationStore`.
Maksymalnie 50 ostatnich wiadomości. Dostęp z wielu wątków (Tomcat + JMS listener).

## Wymagania dot. komentarzy w kodzie
KAŻDY fragment dotyczący JMS musi mieć komentarz po polsku wyjaśniający:
- co robi dana klasa/metoda z perspektywy JMS
- dlaczego tak a nie inaczej (np. dlaczego Queue a nie Topic)
- co dzieje się "pod spodem" (np. że send() jest nieblokujące)
  Format komentarza: // [JMS] ...

## Frontend
Pliki w: `src/main/webapp/`
- `index.html` — dwa panele: formularz (lewo) + lista wiadomości (prawo)
- `style.css`  — dark theme, kolory: #E87322 (orange), #32324F (navy), #27AE60 (green)
- `app.js`     — polling /events co 1000ms, POST do /send, aktualizacja /status

## Jak zbudować i uruchomić
docker compose up --build

Aplikacja: http://localhost:8080
Panel ActiveMQ: http://localhost:8161 (artemis/artemis)

## Jak buildować podczas developmentu (bez Dockera)
mvn package -DskipTests
# Następnie deploy WAR na lokalny Tomcat lub użyj Tomcat w IntelliJ

## Czego NIE robić
- Nie używaj Spring ani żadnych frameworków poza tym co jest w pom.xml
- Nie używaj JNDI do ConnectionFactory
- Nie chowaj logiki JMS w interfejsach/abstrakcjach — ma być płaska i czytelna
- Nie używaj WebSocket — tylko polling HTTP
- web.xml jest opcjonalny — używaj adnotacji (@WebServlet, @WebListener)