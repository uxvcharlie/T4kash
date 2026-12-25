package com.t4kash.api.finance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "retiros")
public class Retiro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_retiro")
    private Integer idRetiro;
    @Column(name = "id_usuario", nullable = false)
    private Integer idUsuario;
    @Column(name = "id_metodo_cobro", nullable = false)
    private Integer idMetodoCobro;
    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "moneda", nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda;
    @Column(name = "entorno_pago", nullable = false, length = 20)
    private String entornoPago;
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_retiro", nullable = false, length = 30)
    private EstadoRetiro estadoRetiro;
    @Column(name = "id_admin")
    private Integer idAdmin;
    @Column(name = "referencia", length = 150)
    private String referencia;
    @Column(name = "motivo_rechazo", length = 300)
    private String motivoRechazo;
    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDateTime fechaSolicitud;
    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;
    @Column(name = "fecha_pago")
    private LocalDateTime fechaPago;

    public Integer getIdRetiro() { return idRetiro; }
    public Integer getIdUsuario() { return idUsuario; }
    public Integer getIdMetodoCobro() { return idMetodoCobro; }
    public BigDecimal getMonto() { return monto; }
    public String getMoneda() { return moneda; }
    public String getEntornoPago() { return entornoPago; }
    public EstadoRetiro getEstadoRetiro() { return estadoRetiro; }
    public Integer getIdAdmin() { return idAdmin; }
    public String getReferencia() { return referencia; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public LocalDateTime getFechaSolicitud() { return fechaSolicitud; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public LocalDateTime getFechaPago() { return fechaPago; }
    public void setIdUsuario(Integer value) { this.idUsuario = value; }
    public void setIdMetodoCobro(Integer value) { this.idMetodoCobro = value; }
    public void setMonto(BigDecimal value) { this.monto = value; }
    public void setMoneda(String value) { this.moneda = value; }
    public void setEntornoPago(String value) { this.entornoPago = value; }
    public void setEstadoRetiro(EstadoRetiro value) { this.estadoRetiro = value; }
    public void setIdAdmin(Integer value) { this.idAdmin = value; }
    public void setReferencia(String value) { this.referencia = value; }
    public void setMotivoRechazo(String value) { this.motivoRechazo = value; }
    public void setFechaSolicitud(LocalDateTime value) { this.fechaSolicitud = value; }
    public void setFechaActualizacion(LocalDateTime value) { this.fechaActualizacion = value; }
    public void setFechaPago(LocalDateTime value) { this.fechaPago = value; }
}
