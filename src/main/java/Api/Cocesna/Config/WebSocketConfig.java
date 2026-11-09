package Api.Cocesna.Config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    // Mismos orígenes extra que usa CORS (variable de entorno CORS_ALLOWED_ORIGINS, separados por coma)
    @Value("${CORS_ALLOWED_ORIGINS:}")
    private String corsAllowedOrigins;

    private TaskScheduler planificadorLatidos;

    @Autowired
    public void setPlanificadorLatidos(@Lazy TaskScheduler taskScheduler) {
        this.planificadorLatidos = taskScheduler;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[]{25000, 25000})
                .setTaskScheduler(planificadorLatidos);
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        List<String> origenes = new ArrayList<>(List.of(
                "https://frontend-three-chi-57.vercel.app",
                "https://appmovil-alpha.vercel.app",
                "https://cocesna-b43e242c6ca9.herokuapp.com",
                "http://localhost:*",
                "http://127.0.0.1:*",
                "http://[::1]:*",
                "capacitor://localhost",
                "http://localhost",
                "https://localhost"
        ));
        if (corsAllowedOrigins != null && !corsAllowedOrigins.isBlank()) {
            for (String origen : corsAllowedOrigins.split(",")) {
                String limpio = origen.trim().replaceAll("/+$", "");
                if (!limpio.isEmpty() && !origenes.contains(limpio)) origenes.add(limpio);
            }
        }
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(origenes.toArray(new String[0]))
                .withSockJS();
    }
}
