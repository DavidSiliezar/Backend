package Api.Cocesna.Email;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:2026fleetmanager@gmail.com}")
    private String remitente;

    // Si hay clave de Brevo se envía por HTTPS (hay hospedajes que bloquean SMTP)
    @Value("${brevo.api-key:}")
    private String brevoApiKey;

    private String brevoUrl = "https://api.brevo.com/v3/smtp/email";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json = new ObjectMapper();

    public EmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    private void enviarCorreoHtml(String destinatario, String asunto, String contenidoHtml) {
        if (destinatario == null || destinatario.isBlank()) {
            return;
        }

        final boolean porBrevo = brevoApiKey != null && !brevoApiKey.isBlank();

        if (!porBrevo && mailSender == null) {
            log.warn("JavaMailSender no está disponible para {}", destinatario);
            return;
        }

        final String remitenteFinal = (remitente != null && !remitente.isBlank()) ? remitente : "2026fleetmanager@gmail.com";

        CompletableFuture.runAsync(() -> {
            if (porBrevo) {
                enviarPorBrevo(remitenteFinal, destinatario.trim(), asunto, contenidoHtml);
                return;
            }
            try {
                MimeMessage mensaje = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");
                helper.setFrom(remitenteFinal, "COCESNA");
                helper.setTo(destinatario.trim());
                helper.setSubject(asunto);
                helper.setText(contenidoHtml, true);
                mailSender.send(mensaje);
                log.info("Notificación enviada exitosamente vía SMTP a {}", destinatario);
            } catch (Exception e) {
                log.error("Error al enviar correo por SMTP a {}: {}", destinatario, e.getMessage());
            }
        });
    }

    private void enviarPorBrevo(String remitenteFinal, String destinatario, String asunto, String contenidoHtml) {
        try {
            String cuerpo = json.writeValueAsString(Map.of(
                    "sender", Map.of("name", "COCESNA", "email", remitenteFinal),
                    "to", List.of(Map.of("email", destinatario)),
                    "subject", asunto,
                    "htmlContent", contenidoHtml));

            HttpRequest peticion = HttpRequest.newBuilder(URI.create(brevoUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("api-key", brevoApiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                    .build();

            HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() / 100 == 2) {
                log.info("Notificación enviada exitosamente vía Brevo a {}", destinatario);
            } else {
                log.error("Brevo rechazó el correo a {}: {} {}", destinatario, respuesta.statusCode(), respuesta.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Error al enviar correo por Brevo a {}: {}", destinatario, e.getMessage());
        }
    }

    public void enviarCodigoRecuperacion(String destinatario, String codigo, String nombreUsuario) {
        String nombre = (nombreUsuario != null && !nombreUsuario.isBlank()) ? nombreUsuario : "Usuario";
        String contenido = "<h2 style='font-size: 16px; font-weight: 700; color: #1e293b; margin-top: 0; margin-bottom: 12px;'>Hola, " + nombre + "</h2>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 16px 0;'>Hemos recibido una solicitud para restablecer la contraseña de acceso a tu cuenta en <strong>COCESNA</strong>.</p>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 20px 0;'>Utiliza el siguiente código de verificación de 6 dígitos en la aplicación web para continuar:</p>"
                + "<div style='background-color: #f8fafc; border: 2px dashed #93c5fd; border-radius: 12px; padding: 18px 16px; text-align: center; margin: 0 0 20px 0;'>"
                + "<div style='font-size: 11px; font-weight: 700; letter-spacing: 1.5px; text-transform: uppercase; color: #64748b; margin-bottom: 6px;'>Tu Código de Seguridad</div>"
                + "<div style='font-family: \"Courier New\", Courier, monospace; font-size: 32px; font-weight: 800; letter-spacing: 8px; color: #1c64f2; margin-left: 8px;'>" + codigo + "</div>"
                + "</div>"
                + "<div style='background-color: #eff6ff; border-left: 4px solid #3b82f6; border-radius: 4px; padding: 10px 14px; margin-bottom: 20px;'>"
                + "<p style='font-size: 13px; color: #1e40af; margin: 0; line-height: 1.5;'>⏱️ <strong>Vigencia:</strong> Este código expirará en <strong>15 minutos</strong> y solo puede ser utilizado una única vez.</p>"
                + "</div>"
                + "<p style='font-size: 13px; color: #64748b; line-height: 1.5; margin: 0;'>🛡️ Si no solicitaste este cambio, puedes ignorar este correo con tranquilidad. Tu contraseña actual permanecerá sin cambios.</p>";

        String html = plantillaBase("Recuperación de Contraseña", "Código de Verificación", "#1c64f2", "#1e40af", contenido);
        enviarCorreoHtml(destinatario, "Código de Recuperación de Contraseña - COCESNA", html);
    }

    public void enviarCodigoPrimerUsuario(String destinatario, String codigo, String nombreUsuario) {
        String nombre = (nombreUsuario != null && !nombreUsuario.isBlank()) ? nombreUsuario : "Administrador";
        String contenido = "<h2 style='font-size: 16px; font-weight: 700; color: #1e293b; margin-top: 0; margin-bottom: 12px;'>¡Bienvenido a COCESNA, " + nombre + "!</h2>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 16px 0;'>Estás configurando la cuenta de <strong>Super Administrador</strong> para la plataforma de gestión de flota.</p>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 20px 0;'>Para verificar tu correo electrónico y completar la activación de tu cuenta, ingresa el siguiente código de verificación:</p>"
                + "<div style='background-color: #f8fafc; border: 2px dashed #93c5fd; border-radius: 12px; padding: 18px 16px; text-align: center; margin: 0 0 20px 0;'>"
                + "<div style='font-size: 11px; font-weight: 700; letter-spacing: 1.5px; text-transform: uppercase; color: #64748b; margin-bottom: 6px;'>Código de Activación</div>"
                + "<div style='font-family: \"Courier New\", Courier, monospace; font-size: 32px; font-weight: 800; letter-spacing: 8px; color: #1c64f2; margin-left: 8px;'>" + codigo + "</div>"
                + "</div>"
                + "<div style='background-color: #eff6ff; border-left: 4px solid #3b82f6; border-radius: 4px; padding: 10px 14px; margin-bottom: 20px;'>"
                + "<p style='font-size: 13px; color: #1e40af; margin: 0; line-height: 1.5;'>⏱️ <strong>Vigencia:</strong> Este código expirará en <strong>15 minutos</strong>.</p>"
                + "</div>"
                + "<p style='font-size: 13px; color: #64748b; line-height: 1.5; margin: 0;'>🛡️ Si no reconoces esta acción, por favor contacta al equipo de infraestructura.</p>";

        String html = plantillaBase("Configuración Inicial", "Código de Activación del Primer Usuario", "#1c64f2", "#1e40af", contenido);
        enviarCorreoHtml(destinatario, "Código de Activación - Primer Usuario COCESNA", html);
    }

    public void enviarAlertaInicioSesion(String destinatario, String nombreUsuario, String ip, String userAgent, String fechaHora) {
        String nombre = (nombreUsuario != null && !nombreUsuario.isBlank()) ? nombreUsuario : "Usuario";
        String contenido = "<h2 style='font-size: 16px; font-weight: 700; color: #1e293b; margin-top: 0; margin-bottom: 12px;'>Hola, " + nombre + "</h2>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 18px 0;'>Te informamos que se ha registrado un <strong>nuevo inicio de sesión</strong> en tu cuenta de COCESNA.</p>"
                + "<div style='background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 16px 20px; margin-bottom: 20px;'>"
                + "<table role='presentation' width='100%' style='font-size: 13px; color: #334155; line-height: 1.8;'>"
                + "<tr><td style='font-weight: 600; width: 40%;'>📅 Fecha y Hora:</td><td>" + fechaHora + "</td></tr>"
                + "<tr><td style='font-weight: 600;'>🌐 Navegador / Equipo:</td><td>" + userAgent + "</td></tr>"
                + "<tr><td style='font-weight: 600;'>📍 Dirección IP:</td><td>" + ip + "</td></tr>"
                + "</table></div>"
                + "<div style='background-color: #eff6ff; border-left: 4px solid #3b82f6; border-radius: 4px; padding: 10px 14px; margin-bottom: 16px;'>"
                + "<p style='font-size: 13px; color: #1e40af; margin: 0;'>🛡️ Si fuiste tú quien inició sesión, no es necesario que realices ninguna acción.</p>"
                + "</div>"
                + "<p style='font-size: 12px; color: #64748b; margin: 0;'>Si no reconoces esta actividad, te recomendamos cambiar tu contraseña de inmediato desde el sistema.</p>";

        String html = plantillaBase("Alerta de Seguridad", "Nuevo inicio de sesión detectado", "#1c64f2", "#1e40af", contenido);
        enviarCorreoHtml(destinatario, "Nuevo inicio de sesión detectado - COCESNA", html);
    }

    public void enviarAlertaActividadSospechosa(String destinatario, String nombreUsuario, String ip, int intentos, String fechaHora) {
        String nombre = (nombreUsuario != null && !nombreUsuario.isBlank()) ? nombreUsuario : "Usuario";
        String contenido = "<h2 style='font-size: 16px; font-weight: 700; color: #991b1b; margin-top: 0; margin-bottom: 12px;'>⚠️ Atención, " + nombre + "</h2>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 18px 0;'>Hemos detectado <strong>múltiples intentos fallidos de inicio de sesión</strong> hacia tu cuenta en COCESNA.</p>"
                + "<div style='background-color: #fef2f2; border: 1px solid #fecaca; border-radius: 12px; padding: 16px 20px; margin-bottom: 20px;'>"
                + "<table role='presentation' width='100%' style='font-size: 13px; color: #991b1b; line-height: 1.8;'>"
                + "<tr><td style='font-weight: 700; width: 45%;'>❌ Intentos fallidos:</td><td><strong>" + intentos + " intentos consecutivos</strong></td></tr>"
                + "<tr><td style='font-weight: 700;'>📅 Fecha y Hora:</td><td>" + fechaHora + "</td></tr>"
                + "<tr><td style='font-weight: 700;'>📍 Dirección IP origen:</td><td>" + ip + "</td></tr>"
                + "</table></div>"
                + "<div style='background-color: #fff7ed; border-left: 4px solid #ea580c; border-radius: 4px; padding: 10px 14px; margin-bottom: 16px;'>"
                + "<p style='font-size: 13px; color: #9a3412; margin: 0;'><strong>Recomendación de seguridad:</strong> Si no fuiste tú quien realizó estos intentos, te aconsejamos restablecer tu contraseña inmediatamente mediante la opción \"¿Olvidaste tu contraseña?\".</p>"
                + "</div>"
                + "<p style='font-size: 12px; color: #64748b; margin: 0;'>COCESNA protege tu cuenta notificándote ante cualquier intento de acceso no autorizado.</p>";

        String html = plantillaBase("Actividad Sospechosa", "Intentos de acceso no autorizados", "#dc2626", "#991b1b", contenido);
        enviarCorreoHtml(destinatario, "⚠️ Alerta de Seguridad: Intentos de acceso fallidos - COCESNA", html);
    }

    public void enviarAlertaCambioTelefono(String destinatario, String nombreUsuario, String telefonoAnterior, String telefonoNuevo) {
        String nombre = (nombreUsuario != null && !nombreUsuario.isBlank()) ? nombreUsuario : "Usuario";
        String telAnt = (telefonoAnterior != null && !telefonoAnterior.isBlank()) ? telefonoAnterior : "No registrado";
        String telNue = (telefonoNuevo != null && !telefonoNuevo.isBlank()) ? telefonoNuevo : "No especificado";

        String contenido = "<h2 style='font-size: 16px; font-weight: 700; color: #1e293b; margin-top: 0; margin-bottom: 12px;'>Hola, " + nombre + "</h2>"
                + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 18px 0;'>Te informamos que el <strong>número de teléfono</strong> vinculado a tu perfil de COCESNA ha sido actualizado.</p>"
                + "<div style='background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 16px 20px; margin-bottom: 20px;'>"
                + "<table role='presentation' width='100%' style='font-size: 13px; color: #334155; line-height: 1.8;'>"
                + "<tr><td style='font-weight: 600; width: 45%;'>📞 Teléfono anterior:</td><td style='color: #64748b; text-decoration: line-through;'>" + telAnt + "</td></tr>"
                + "<tr><td style='font-weight: 600;'>📱 Nuevo teléfono:</td><td style='color: #16a34a; font-weight: 700;'>" + telNue + "</td></tr>"
                + "</table></div>"
                + "<div style='background-color: #eff6ff; border-left: 4px solid #3b82f6; border-radius: 4px; padding: 10px 14px; margin-bottom: 16px;'>"
                + "<p style='font-size: 13px; color: #1e40af; margin: 0;'>Si tú realizaste este cambio, puedes ignorar este mensaje.</p>"
                + "</div>"
                + "<p style='font-size: 12px; color: #64748b; margin: 0;'>Si no autorizaste esta modificación, ponte en contacto con el administrador del sistema inmediatamente.</p>";

        String html = plantillaBase("Actualización de Perfil", "Número de contacto modificado", "#1c64f2", "#1e40af", contenido);
        enviarCorreoHtml(destinatario, "Actualización de número telefónico - COCESNA", html);
    }

    public void enviarAlertaCambioCorreo(String correoAnterior, String correoNuevo, String nombreUsuario) {
        String nombre = (nombreUsuario != null && !nombreUsuario.isBlank()) ? nombreUsuario : "Usuario";

        if (correoAnterior != null && !correoAnterior.isBlank()) {
            String contenidoAnterior = "<h2 style='font-size: 16px; font-weight: 700; color: #1e293b; margin-top: 0; margin-bottom: 12px;'>Hola, " + nombre + "</h2>"
                    + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 18px 0;'>Te notificamos que la dirección de correo electrónico vinculada a tu cuenta de COCESNA ha sido modificada por:</p>"
                    + "<div style='background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 16px 20px; margin-bottom: 20px; text-align: center;'>"
                    + "<span style='font-size: 15px; font-weight: 700; color: #1c64f2;'>" + correoNuevo + "</span>"
                    + "</div>"
                    + "<div style='background-color: #fef2f2; border-left: 4px solid #ef4444; border-radius: 4px; padding: 10px 14px; margin-bottom: 16px;'>"
                    + "<p style='font-size: 13px; color: #991b1b; margin: 0;'><strong>¿No fuiste tú?</strong> Si no realizaste esta acción, comunícate de inmediato con el soporte o administrador de COCESNA para proteger tu acceso.</p>"
                    + "</div>";

            String htmlAnterior = plantillaBase("Seguridad de la Cuenta", "Cambio de correo electrónico registrado", "#ea580c", "#c2410c", contenidoAnterior);
            enviarCorreoHtml(correoAnterior, "Aviso de cambio de correo electrónico - COCESNA", htmlAnterior);
        }

        if (correoNuevo != null && !correoNuevo.isBlank() && !correoNuevo.equalsIgnoreCase(correoAnterior)) {
            String contenidoNuevo = "<h2 style='font-size: 16px; font-weight: 700; color: #1e293b; margin-top: 0; margin-bottom: 12px;'>Hola, " + nombre + "</h2>"
                    + "<p style='font-size: 14px; line-height: 1.6; color: #475569; margin: 0 0 18px 0;'>Tu dirección de correo electrónico ha sido actualizada exitosamente en COCESNA.</p>"
                    + "<div style='background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 12px; padding: 16px 20px; margin-bottom: 20px;'>"
                    + "<p style='font-size: 13px; color: #166534; margin: 0;'>A partir de ahora, deberás utilizar esta dirección (<strong>" + correoNuevo + "</strong>) para iniciar sesión y recibir notificaciones.</p>"
                    + "</div>";

            String htmlNuevo = plantillaBase("Bienvenido a tu nuevo correo", "Actualización confirmada", "#16a34a", "#15803d", contenidoNuevo);
            enviarCorreoHtml(correoNuevo, "Confirmación de nuevo correo electrónico - COCESNA", htmlNuevo);
        }
    }

    private String plantillaBase(String tituloCabecera, String subtitulo, String colorGradienteInicio, String colorGradienteFin, String contenido) {
        int anio = java.time.Year.now().getValue();
        return "<!DOCTYPE html><html lang='es'><head><meta charset='UTF-8'><meta name='viewport' content='width=device-width, initial-scale=1.0'></head>"
                + "<body style='font-family: -apple-system, BlinkMacSystemFont, \"Segoe UI\", Roboto, Helvetica, Arial, sans-serif; background-color: #f1f5f9; margin: 0; padding: 30px 15px; color: #0f172a;'>"
                + "<table role='presentation' width='100%' border='0' cellspacing='0' cellpadding='0'><tr><td align='center'>"
                + "<table role='presentation' width='100%' style='max-width: 520px; background-color: #ffffff; border-radius: 16px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.1); border: 1px solid #e2e8f0;' border='0' cellspacing='0' cellpadding='0'>"
                + "<tr><td style='background: linear-gradient(135deg, " + colorGradienteInicio + " 0%, " + colorGradienteFin + " 100%); padding: 32px 24px; text-align: center; color: #ffffff;'>"
                + "<div style='display: inline-block; background-color: rgba(255, 255, 255, 0.18); border-radius: 10px; padding: 6px 14px; margin-bottom: 10px;'>"
                + "<span style='font-size: 18px; font-weight: 800; letter-spacing: 0.5px; color: #ffffff;'>COCESNA</span></div>"
                + "<h1 style='margin: 0; font-size: 20px; font-weight: 700; color: #ffffff;'>" + tituloCabecera + "</h1>"
                + (subtitulo != null && !subtitulo.isBlank() ? "<p style='margin: 6px 0 0 0; font-size: 13px; color: rgba(255,255,255,0.85);'>" + subtitulo + "</p>" : "")
                + "</td></tr>"
                + "<tr><td style='padding: 32px 28px;'>" + contenido + "</td></tr>"
                + "<tr><td style='background-color: #f8fafc; border-top: 1px solid #e2e8f0; padding: 18px 24px; text-align: center; font-size: 12px; color: #94a3b8; line-height: 1.5;'>"
                + "<p style='margin: 0 0 4px 0;'>Mensaje automático del sistema COCESNA.</p>"
                + "<p style='margin: 0;'>© " + anio + " COCESNA. Todos los derechos reservados.</p>"
                + "</td></tr></table></td></tr></table></body></html>";
    }
}
