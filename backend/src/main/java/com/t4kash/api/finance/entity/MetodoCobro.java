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

import java.time.LocalDateTime;

/**
 * Cuenta bancaria para recibir retiros. Los datos no se editan: cambiar de cuenta crea otra fila,
 * asi un retiro sigue apuntando a la que se pago.
 */
@Entity
@Table(name = "metodos_cobro_usuario")
public class MetodoCobro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_metodo_cobro")
    private Integer idMetodoCobro;
    @Column(name = "id_usuario", nullable = false)
    private Integer idUsuario;
    @Column(name = "proveedor", nullable = false, length = 30)
    private String proveedor;
    @Column(name = "alias_metodo", nullable = false, length = 80)
    private String aliasMetodo;
    @Column(name = "referencia_tokenizada", nullable = false, length = 255)
    private String referenciaTokenizada;
    @Column(name = "ultimos_cuatro", length = 4)
    private String ultimosCuatro;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "moneda", nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda;
    @Column(name = "predeterminado", nullable = false)
    private boolean predeterminado;
    @Column(name = "estado_metodo", nullable = false, length = 30)
    private String estadoMetodo;
    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;
    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;
    @Enumerated(EnumType.STRING)
    @Column(name = "banco", length = 30)
    private Banco banco;
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_cuenta", length = 20)
    private TipoCuenta tipoCuenta;
    @Column(name = "titular", length = 120)
    private String titular;
    /** Cifrado: solo lo lee AccountNumberCipher. */
    @Column(name = "numero_cuenta", length = 120)
    private String numeroCuenta;

    public Integer getIdMetodoCobro() { return idMetodoCobro; }
    public String getUltimosCuatro() { return ultimosCuatro; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public Banco getBanco() { return banco; }
    public String getNombreBanco() { return banco == null ? null : banco.getNombre(); }
    public TipoCuenta getTipoCuenta() { return tipoCuenta; }
    public String getTitular() { return titular; }
    public String getNumeroCuenta() { return numeroCuenta; }
    /** Ata el numero cifrado a esta fila y a esta persona. */
    public String contextoDeCifrado() { return idUsuario + ":" + referenciaTokenizada; }
    public void setIdUsuario(Integer value) { this.idUsuario = value; }
    public void setProveedor(String value) { this.proveedor = value; }
    public void setAliasMetodo(String value) { this.aliasMetodo = value; }
    public void setReferenciaTokenizada(String value) { this.referenciaTokenizada = value; }
    public void setUltimosCuatro(String value) { this.ultimosCuatro = value; }
    public void setMoneda(String value) { this.moneda = value; }
    public void setPredeterminado(boolean value) { this.predeterminado = value; }
    public void setEstadoMetodo(String value) { this.estadoMetodo = value; }
    public void setFechaCreacion(LocalDateTime value) { this.fechaCreacion = value; }
    public void setFechaActualizacion(LocalDateTime value) { this.fechaActualizacion = value; }
    public void setBanco(Banco value) { this.banco = value; }
    public void setTipoCuenta(TipoCuenta value) { this.tipoCuenta = value; }
    public void setTitular(String value) { this.titular = value; }
    public void setNumeroCuenta(String value) { this.numeroCuenta = value; }
}
