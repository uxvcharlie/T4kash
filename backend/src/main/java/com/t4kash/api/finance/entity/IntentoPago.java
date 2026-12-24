package com.t4kash.api.finance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Un checkout creado en Pagadito para un pago; un pago puede tener varios. */
@Entity
@Table(name = "intentos_pago")
public class IntentoPago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_intento")
    private Long idIntento;
    @Column(name = "id_pago", nullable = false)
    private Integer idPago;
    @Column(name = "referencia_comercio", nullable = false, length = 100)
    private String referenciaComercio;
    @Column(name = "referencia_proveedor", length = 150)
    private String referenciaProveedor;
    @Column(name = "url_checkout", length = 1000)
    private String urlCheckout;
    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    public Long getIdIntento() { return idIntento; }
    public Integer getIdPago() { return idPago; }
    public String getReferenciaComercio() { return referenciaComercio; }
    public String getReferenciaProveedor() { return referenciaProveedor; }
    public String getUrlCheckout() { return urlCheckout; }

    public void setIdIntento(Long value) { this.idIntento = value; }
    public void setIdPago(Integer value) { this.idPago = value; }
    public void setReferenciaComercio(String value) { this.referenciaComercio = value; }
    public void setReferenciaProveedor(String value) { this.referenciaProveedor = value; }
    public void setUrlCheckout(String value) { this.urlCheckout = value; }
    public void setFechaCreacion(LocalDateTime value) { this.fechaCreacion = value; }
}
