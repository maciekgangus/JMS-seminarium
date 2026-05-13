package pl.demo.jms;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * [JMS] StatusServlet sprawdza żywotność połączenia z brokerem.
 * Tworzy krótkotrwałe połączenie testowe — jeśli broker żyje, połączenie się uda.
 * Nie używamy tu pełnego konsumenta — tylko testujemy dostępność TCP + autentykację.
 */
@WebServlet("/status")
public class StatusServlet extends HttpServlet {

    private static final ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");

        String url  = System.getenv().getOrDefault("ACTIVEMQ_URL", "tcp://localhost:61616");
        String user = System.getenv().getOrDefault("ACTIVEMQ_USER", "artemis");
        String pass = System.getenv().getOrDefault("ACTIVEMQ_PASSWORD", "artemis");

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("queue", NotificationStore.QUEUE_NAME);
        status.put("total", NotificationStore.count());
        status.put("brokerUrl", url);

        try {
            // [JMS] Tworzymy krótkotrwałe połączenie testowe — connection.close() natychmiast.
            // Samo createConnection() weryfikuje TCP i autentykację SASL — start() nie jest tu potrzebny
            // (aktywuje dostarczanie wiadomości, ale nie mamy tu żadnego konsumenta).
            ConnectionFactory cf = new ActiveMQConnectionFactory(url, user, pass);
            try (Connection c = cf.createConnection()) {
                status.put("broker", "online");
            }
        } catch (Exception e) {
            // [JMS] Broker offline — aplikacja działa, ale wiadomości nie dotrą do kolejki.
            status.put("broker", "offline");
            status.put("error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }

        mapper.writeValue(resp.getWriter(), status);
    }
}
