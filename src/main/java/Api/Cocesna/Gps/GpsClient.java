package Api.Cocesna.Gps;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class GpsClient {

    private static final long TTL_TOKEN_MS = 6L * 60 * 60 * 1000;
    private static final long TTL_DISPOSITIVOS_MS = 10_000;

    private final String baseUrl;
    private final String email;
    private final String password;
    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ReentrantLock lockToken = new ReentrantLock();
    private final ReentrantLock lockDatos = new ReentrantLock();

    private static final int MAX_DIRECCIONES = 500;
    private final java.util.concurrent.ConcurrentHashMap<String, String> direcciones = new java.util.concurrent.ConcurrentHashMap<>();

    private volatile String token;
    private volatile long tokenExpira;
    private volatile JsonNode dispositivos;
    private volatile long dispositivosExpira;

    public GpsClient(
            @Value("${gps.base-url:}") String baseUrl,
            @Value("${gps.email:}") String email,
            @Value("${gps.password:}") String password) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.email = email == null ? "" : email.trim();
        this.password = password == null ? "" : password;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    public boolean configurado() {
        return !baseUrl.isEmpty() && !email.isEmpty() && !password.isEmpty();
    }

    public String urlPortal() {
        return baseUrl;
    }

    public JsonNode obtenerDispositivos() {
        if (!configurado()) {
            throw new GpsException("La integración GPS no está configurada en el servidor");
        }
        long ahora = System.currentTimeMillis();
        JsonNode cache = dispositivos;
        if (cache != null && ahora < dispositivosExpira) {
            return cache;
        }
        lockDatos.lock();
        try {
            ahora = System.currentTimeMillis();
            if (dispositivos != null && ahora < dispositivosExpira) {
                return dispositivos;
            }
            JsonNode respuesta = consultarDispositivos(false);
            dispositivos = respuesta;
            dispositivosExpira = System.currentTimeMillis() + TTL_DISPOSITIVOS_MS;
            return respuesta;
        } catch (GpsException e) {
            if (dispositivos != null) {
                return dispositivos;
            }
            throw e;
        } finally {
            lockDatos.unlock();
        }
    }

    public String direccion(double lat, double lng) {
        if (!configurado()) {
            throw new GpsException("La integración GPS no está configurada en el servidor");
        }
        String clave = String.format(java.util.Locale.ROOT, "%.4f,%.4f", lat, lng);
        String guardada = direcciones.get(clave);
        if (guardada != null) {
            return guardada;
        }
        String encontrada = consultarDireccion(lat, lng, false);
        if (encontrada != null && !encontrada.isBlank()) {
            if (direcciones.size() >= MAX_DIRECCIONES) {
                direcciones.clear();
            }
            direcciones.put(clave, encontrada);
        }
        return encontrada == null ? "" : encontrada;
    }

    private String consultarDireccion(double lat, double lng, boolean reintento) {
        String hash = tokenVigente();
        String url = baseUrl + "/api/geo_address?lat=" + lat + "&lon=" + lng + "&user_api_hash=" + URLEncoder.encode(hash, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if ((response.statusCode() == 401 || response.statusCode() == 403) && !reintento) {
            invalidarToken();
            return consultarDireccion(lat, lng, true);
        }
        if (response.statusCode() >= 400) {
            return "";
        }
        String cuerpo = response.body() == null ? "" : response.body().trim();
        try {
            JsonNode json = mapper.readTree(cuerpo);
            if (json.isString()) {
                return json.asString();
            }
            for (String campo : new String[] {"data", "address", "direccion"}) {
                JsonNode valor = json.get(campo);
                if (valor != null && valor.isString()) {
                    return valor.asString();
                }
            }
            return "";
        } catch (Exception e) {
            return cuerpo.startsWith("<") ? "" : cuerpo;
        }
    }

    private JsonNode consultarDispositivos(boolean reintento) {
        String hash = tokenVigente();
        String url = baseUrl + "/api/get_devices?lang=es&user_api_hash=" + URLEncoder.encode(hash, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if ((response.statusCode() == 401 || response.statusCode() == 403) && !reintento) {
            invalidarToken();
            return consultarDispositivos(true);
        }
        if (response.statusCode() >= 400) {
            throw new GpsException("El portal GPS respondió con el estado " + response.statusCode());
        }
        return leer(response.body());
    }

    private String tokenVigente() {
        String actual = token;
        if (actual != null && System.currentTimeMillis() < tokenExpira) {
            return actual;
        }
        lockToken.lock();
        try {
            if (token != null && System.currentTimeMillis() < tokenExpira) {
                return token;
            }
            String cuerpo = formulario(Map.of("email", email, "password", password));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/login"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                    .build();
            HttpResponse<String> response = enviar(request);
            JsonNode json = leer(response.body());
            JsonNode hash = json.get("user_api_hash");
            if (response.statusCode() >= 400 || hash == null || hash.asText().isBlank()) {
                throw new GpsException("No se pudo autenticar contra el portal GPS");
            }
            token = hash.asText();
            tokenExpira = System.currentTimeMillis() + TTL_TOKEN_MS;
            return token;
        } finally {
            lockToken.unlock();
        }
    }

    private void invalidarToken() {
        token = null;
        tokenExpira = 0;
    }

    private HttpResponse<String> enviar(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GpsException("Consulta al portal GPS interrumpida");
        } catch (Exception e) {
            throw new GpsException("No se pudo contactar el portal GPS");
        }
    }

    private JsonNode leer(String cuerpo) {
        try {
            return mapper.readTree(cuerpo);
        } catch (Exception e) {
            throw new GpsException("Respuesta no válida del portal GPS");
        }
    }

    private static String formulario(Map<String, String> campos) {
        StringBuilder sb = new StringBuilder();
        campos.forEach((k, v) -> {
            if (sb.length() > 0) sb.append('&');
            sb.append(URLEncoder.encode(k, StandardCharsets.UTF_8)).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8));
        });
        return sb.toString();
    }

    public static class GpsException extends RuntimeException {
        public GpsException(String mensaje) {
            super(mensaje);
        }
    }
}
