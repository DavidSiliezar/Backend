package ApiFleetManager.FleetManager.Config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(
                    "https://frontendfleetmanager.vercel.app",
                    "https://frontend-three-chi-57.vercel.app",
                    "https://aplicacionmovilptc2026.vercel.app",
                    "https://cocesna-b43e242c6ca9.herokuapp.com",
                    "https://fleetmanagerapi-ead7bae680d5.herokuapp.com",
                    "http://localhost:*",
                    "http://127.0.0.1:*",
                    "http://[::1]:*",
                    "capacitor://localhost",
                    "http://localhost",
                    "https://localhost"
                )
                .withSockJS();
    }
}
