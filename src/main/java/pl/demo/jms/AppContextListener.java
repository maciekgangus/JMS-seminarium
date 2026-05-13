package pl.demo.jms;

import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.MessageConsumer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

import java.util.logging.Logger;

/**
 * [JMS] ServletContextListener startuje i zatrzymuje konsumenta JMS razem z aplikacją.
 * @WebListener sprawia że Tomcat rejestruje tę klasę automatycznie — bez wpisów w web.xml.
 * Alternatywa: Message-Driven Bean (MDB) w pełnym serwerze EE — ale to wymagałoby WildFly.
 */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger log = Logger.getLogger(AppContextListener.class.getName());

    // [JMS] Connection i Session trzymamy jako pola — muszą żyć przez cały czas działania app.
    // Zamykamy je w contextDestroyed() żeby nie zostawić zasobów na brokerze.
    private Connection connection;
    private Session session;
    private MessageConsumer consumer;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        String url  = System.getenv().getOrDefault("ACTIVEMQ_URL", "tcp://localhost:61616");
        String user = System.getenv().getOrDefault("ACTIVEMQ_USER", "artemis");
        String pass = System.getenv().getOrDefault("ACTIVEMQ_PASSWORD", "artemis");

        try {
            // [JMS] ConnectionFactory to punkt wejścia do JMS — analogia do DataSource w JDBC.
            // Tworzymy ją bezpośrednio z biblioteką Artemis, bez JNDI.
            // ConnectionFactory jest bezstanowy — nie musimy go trzymać jako pole.
            ConnectionFactory cf = new ActiveMQConnectionFactory(url, user, pass);

            // [JMS] Connection to fizyczne połączenie TCP z brokerem.
            connection = cf.createConnection();

            // [JMS] Session to jednostka pracy JMS — tu AUTO_ACKNOWLEDGE oznacza że broker
            // automatycznie potwierdza odbiór po powrocie z onMessage(). Brak potwierdzenia = retry.
            // Uwaga: przy wyjątku niezłapanym w onMessage() zachowanie zależy od konfiguracji brokera
            // — wiadomość może trafić do Dead Letter Address zamiast do ponownej kolejki.
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);

            // [JMS] Queue = model Point-to-Point — wiadomość trafia do JEDNEGO konsumenta.
            // W przeciwieństwie do Topic, gdzie każdy subskrybent dostaje kopię.
            Queue queue = session.createQueue(NotificationStore.QUEUE_NAME);

            consumer = session.createConsumer(queue);

            // [JMS] Rejestrujemy nasz listener — od tej chwili Artemis wołać będzie onMessage()
            // w osobnym wątku za każdą nową wiadomość na kolejce.
            consumer.setMessageListener(new NotificationConsumer());

            // [JMS] start() musi być wywołane PO setMessageListener() — wywołanie przed
            // rejestracją listenera spowodowałoby wyścig: wiadomość mogłaby dotrzeć
            // zanim listener jest zarejestrowany.
            connection.start();
            log.info("[JMS] Konsument uruchomiony, nasłuchuje na kolejce: " + NotificationStore.QUEUE_NAME + " @ " + url);

        } catch (JMSException e) {
            log.severe("[JMS] Nie można połączyć się z brokerem: " + e.getMessage());
            // [JMS] Sprzątamy częściowo zainicjowane zasoby — otwarte połączenie bez konsumenta
            // blokowałoby slot na brokerze aż do restartu aplikacji.
            closeResources();
            // [JMS] Nie rzucamy wyjątku — aplikacja startuje nawet bez brokera.
            // StatusServlet poinformuje frontend że broker jest offline.
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // [JMS] Zamykamy zasoby w odwrotnej kolejności: consumer → session → connection.
        // Niezamknięte połączenia blokują sloty na brokerze i powodują wycieki pamięci.
        closeResources();
        log.info("[JMS] Konsument zamknięty.");
    }

    private void closeResources() {
        try { if (consumer   != null) { consumer.close();   consumer   = null; } } catch (JMSException e) { log.warning("[JMS] Błąd zamykania consumer: "   + e.getMessage()); }
        try { if (session    != null) { session.close();    session    = null; } } catch (JMSException e) { log.warning("[JMS] Błąd zamykania session: "    + e.getMessage()); }
        try { if (connection != null) { connection.close(); connection = null; } } catch (JMSException e) { log.warning("[JMS] Błąd zamykania connection: " + e.getMessage()); }
    }
}
