package pl.demo.jms;

import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.TextMessage;
import pl.demo.jms.model.Notification;

import java.time.Instant;
import java.util.logging.Logger;

/**
 * [JMS] MessageListener to interfejs JMS — Artemis woła onMessage() w osobnym wątku
 * za każdym razem gdy na kolejce pojawi się nowa wiadomość.
 * Konsument nie odpytuje (polling) brokera — broker sam popycha wiadomość (push model).
 */
public class NotificationConsumer implements MessageListener {

    private static final Logger log = Logger.getLogger(NotificationConsumer.class.getName());

    @Override
    public void onMessage(Message message) {
        // [JMS] onMessage() jest wołany asynchronicznie — HTTP request nadawcy
        // dawno już wrócił z 202 Accepted zanim ten kod się wykona.
        try {
            if (message instanceof TextMessage textMessage) {
                String body = textMessage.getText();

                // [JMS] Odczytujemy właściwości ustawione przez producenta w SendServlet.
                // browserSentAt — timestamp kliknięcia w przeglądarce (end-to-end delta)
                // sentAt        — timestamp wywołania JMS send() na serwerze
                String browserSentAtStr = message.getStringProperty("browserSentAt");
                String sentAtStr        = message.getStringProperty("sentAt");
                Instant browserSentAt = browserSentAtStr != null ? Instant.parse(browserSentAtStr) : Instant.now();
                Instant sentAt        = sentAtStr        != null ? Instant.parse(sentAtStr)        : Instant.now();

                NotificationStore.add(new Notification(body, browserSentAt, sentAt));
                log.info("[JMS] Odebrano wiadomość z kolejki: " + body);
            }
        } catch (JMSException e) {
            log.severe("[JMS] Błąd JMS odczytu wiadomości: " + e.getMessage());
        } catch (Exception e) {
            // [JMS] Łapiemy również wyjątki niezwiązane z JMS (np. DateTimeParseException
            // dla nieprawidłowego sentAt). Niezłapany wyjątek z onMessage() może spowodować
            // utratę wiadomości lub nieokreślone zachowanie brokera.
            log.severe("[JMS] Nieoczekiwany błąd w onMessage(): " + e.getMessage());
        }
    }
}
