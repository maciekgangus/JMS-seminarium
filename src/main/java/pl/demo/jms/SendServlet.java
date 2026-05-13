package pl.demo.jms;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSContext;
import jakarta.jms.Queue;
import jakarta.jms.TextMessage;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.logging.Logger;

/**
 * [JMS] SendServlet pełni rolę PRODUCENTA wiadomości JMS.
 * Każde żądanie HTTP POST tłumaczy na wiadomość w kolejce "notifications".
 * To jest moment gdzie świat HTTP (synchroniczny, request-response) spotyka JMS (asynchroniczny).
 */
@WebServlet("/send")
public class SendServlet extends HttpServlet {

    private static final Logger log = Logger.getLogger(SendServlet.class.getName());
    private static final ObjectMapper mapper = new ObjectMapper();

    // [JMS] ConnectionFactory przechowujemy jako pole serwletu — jest thread-safe i tworzony raz.
    // Tworzenie nowej fabryki na każde żądanie otwierałoby nowe połączenie TCP z brokerem.
    private ConnectionFactory cf;

    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        String url  = System.getenv().getOrDefault("ACTIVEMQ_URL", "tcp://localhost:61616");
        String user = System.getenv().getOrDefault("ACTIVEMQ_USER", "artemis");
        String pass = System.getenv().getOrDefault("ACTIVEMQ_PASSWORD", "artemis");
        // [JMS] ConnectionFactory to fabryka połączeń z brokerem — analogia do DataSource w JDBC.
        // Tworzymy ją bezpośrednio przez konstruktor Artemis, bez JNDI.
        cf = new ActiveMQConnectionFactory(url, user, pass);
        log.info("[JMS] SendServlet zainicjowany, broker: " + url);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String msg = req.getParameter("msg");

        if (msg == null || msg.isBlank()) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            resp.setContentType("application/json;charset=UTF-8");
            mapper.writeValue(resp.getWriter(), Map.of("error", "Parametr 'msg' jest wymagany"));
            return;
        }

        try {
            // [JMS] JMSContext to uproszczone API z JMS 2.0 — łączy w sobie Connection i Session.
            // try-with-resources automatycznie zamyka kontekst po bloku — ważne dla zasobów TCP.
            try (JMSContext ctx = cf.createContext()) {

                // [JMS] Queue = kolejka Point-to-Point — wiadomość trafi dokładnie do jednego konsumenta.
                // Gdybyśmy chcieli broadcast do wielu odbiorców, użylibyśmy Topic.
                Queue queue = ctx.createQueue(NotificationStore.QUEUE_NAME);

                // [JMS] TextMessage to najprostszy typ wiadomości JMS — payload to zwykły String.
                // Inne typy: BytesMessage, MapMessage, ObjectMessage — ale TextMessage + JSON to standard.
                TextMessage message = ctx.createTextMessage(msg);

                // [JMS] Ustawiamy dwa timestampy jako właściwości wiadomości:
                // browserSentAt — czas kliknięcia "Wyślij" w przeglądarce (przesłany jako parametr POST)
                // sentAt        — czas wywołania send() po stronie serwera
                // Konsument odczyta oba w onMessage() i przekaże do UI przez /events.
                String browserSentAt = req.getParameter("browserSentAt");
                if (browserSentAt != null) message.setStringProperty("browserSentAt", browserSentAt);
                message.setStringProperty("sentAt", Instant.now().toString());

                // [JMS] send() jest nieblokujące z perspektywy nadawcy — wiadomość trafia do brokera
                // i metoda wraca natychmiast. HTTP 202 może wrócić zanim konsument odczyta wiadomość.
                // To jest sedno asynchroniczności: nadawca nie czeka na odbiorcę.
                ctx.createProducer().send(queue, message);

                log.info("Wysłano wiadomość do kolejki: " + msg);
            }

            resp.setStatus(HttpServletResponse.SC_ACCEPTED); // 202 — "przyjęto do kolejki"
            resp.setContentType("application/json;charset=UTF-8");
            mapper.writeValue(resp.getWriter(), Map.of("status", "queued", "msg", msg));

        } catch (Exception e) {
            log.severe("Błąd wysyłania wiadomości JMS: " + e.getMessage());
            resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            resp.setContentType("application/json;charset=UTF-8");
            String detail = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            mapper.writeValue(resp.getWriter(), Map.of("error", "Broker niedostępny: " + detail));
        }
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) {
        resp.setHeader("Access-Control-Allow-Origin", "*");
        resp.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
        resp.setStatus(HttpServletResponse.SC_OK);
    }
}
