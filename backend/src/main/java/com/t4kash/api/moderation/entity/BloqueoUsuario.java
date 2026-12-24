package com.t4kash.api.moderation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "bloqueos_usuarios")
public class BloqueoUsuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_bloqueo")
    private Integer idBloqueo;

    @Column(name = "id_usuario_bloquea", nullable = false)
    private Integer idUsuarioBloquea;

    @Column(name = "id_usuario_bloqueado", nullable = false)
    private Integer idUsuarioBloqueado;

    @Column(name = "motivo", length = 300)
    private String motivo;

    @Column(name = "fecha_bloqueo", nullable = false)
    private LocalDateTime fechaBloqueo;

    public Integer getIdUsuarioBloqueado() {
        return idUsuarioBloqueado;
    }
}
