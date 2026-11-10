package Api.Cocesna.Config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class TiempoRealInterceptor implements HandlerInterceptor {

    private static final Set<String> METODOS_MUTACION = Set.of("POST", "PUT", "PATCH", "DELETE");

    static final Map<String, List<String>> TEMAS_POR_RECURSO = Map.of(
            "asignaciones", List.of("/topic/vehiculos", "/topic/asignaciones"),
            "detallemantenimientos", List.of("/topic/mantenimientos"),
            "servicios", List.of("/topic/mantenimientos"),
            "tipomantenimientos", List.of("/topic/mantenimientos"),
            "recordatorios", List.of("/topic/mantenimientos"),
            "tipos", List.of("/topic/vehiculos"),
            "rols", List.of("/topic/usuarios"),
            "usuarios", List.of("/topic/trabajadores")
    );

    private final ObjectProvider<SimpMessagingTemplate> mensajeria;

    public TiempoRealInterceptor(ObjectProvider<SimpMessagingTemplate> mensajeria) {
        this.mensajeria = mensajeria;
    }

    static String recurso(String ruta) {
        if (ruta == null) return null;
        int inicio = ruta.indexOf("/api/");
        if (inicio < 0) return null;
        String resto = ruta.substring(inicio + 5);
        int fin = resto.indexOf('/');
        return fin < 0 ? resto : resto.substring(0, fin);
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (ex != null || !METODOS_MUTACION.contains(request.getMethod())) return;
        int estado = response.getStatus();
        if (estado < 200 || estado >= 300) return;
        List<String> temas = TEMAS_POR_RECURSO.get(recurso(request.getRequestURI()));
        if (temas == null) return;
        SimpMessagingTemplate plantilla = mensajeria.getIfAvailable();
        if (plantilla == null) return;
        for (String tema : temas) {
            try {
                plantilla.convertAndSend(tema, "UPDATE");
            } catch (RuntimeException e) {
                log.warn("No se pudo emitir {} en tiempo real: {}", tema, e.getMessage());
            }
        }
    }
}
