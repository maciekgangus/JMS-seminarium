package pl.demo.jms.model;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/**
 * [JMS] POJO reprezentujący pojedynczą wiadomość odebraną z kolejki.
 * browserSentAt = kiedy użytkownik kliknął "Wyślij" w przeglądarce.
 * sentAt        = kiedy SendServlet wywołał jms send() (wiadomość trafiła do brokera).
 * receivedAt    = kiedy onMessage() odebrał wiadomość (po stronie konsumenta).
 * Delta browserSentAt→receivedAt pokazuje PEŁNY czas przejścia widoczny z perspektywy użytkownika.
 */
public final class Notification {

    private static final AtomicLong COUNTER = new AtomicLong(0);

    private final long id;
    private final String message;
    private final Instant browserSentAt;
    private final Instant sentAt;
    private final Instant receivedAt;

    public Notification(String message, Instant browserSentAt, Instant sentAt) {
        this.id = COUNTER.incrementAndGet();
        this.message = message;
        this.browserSentAt = browserSentAt;
        this.sentAt = sentAt;
        this.receivedAt = Instant.now();
    }

    public long getId() { return id; }
    public String getMessage() { return message; }
    public String getBrowserSentAt() { return browserSentAt.toString(); }
    public String getSentAt() { return sentAt.toString(); }
    public String getReceivedAt() { return receivedAt.toString(); }
}
