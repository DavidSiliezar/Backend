package ApiFleetManager.FleetManager.Usuario.Entity;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_USUARIO", indexes = {
    @Index(name = "idx_usuario_correo", columnList = "CORREO"),
    @Index(name = "idx_usuario_nombre", columnList = "NOMBRE")
})
public class UsuarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_USUARIO")
    private Integer idUsuario;

    @Column(name = "NOMBRE", nullable = false, length = 50)
    private String nombre;

    @Column(name = "APELLIDO", nullable = false, length = 50)
    private String apellido;

    @Column(name = "CARNET", nullable = false, unique = true, length = 15)
    private String carnet;

    @Column(name = "DUI", nullable = false, unique = true, length = 20)
    private String dui;

    @Column(name = "TELEFONO", nullable = false, unique = true, length = 9)
    private String telefono;

    @Column(name = "PAIS", nullable = false, length = 2)
    private String pais = "SV";

    @Column(name = "CORREO", nullable = false, unique = true, length = 50)
    private String correo;

    @Column(name = "PASSWORDHASH", nullable = false, length = 255)
    private String passwordhash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_ROL", nullable = false)
    private RolEntity rol;

    /** 1 = activo, 0 = dado de baja. Las cuentas inactivas se conservan como historial y no pueden iniciar sesion. */
    @Column(name = "ACTIVO", nullable = false)
    private Integer activo = 1;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_BAJA")
    private java.util.Date fechaBaja;

    @Column(name = "MOTIVO_BAJA", length = 300)
    private String motivoBaja;

    /** Claves de pantallas web permitidas, separadas por coma. null = las de su rol por defecto. */
    @Column(name = "INTERFACES", length = 500)
    private String interfaces;

    @Column(name = "IMAGEN", length = 250)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 250)
    private String imagenPublicId;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "usuario", fetch = FetchType.LAZY)
    private List<AsignacionvehiculoEntity> asignaciones = new ArrayList<>();
}

