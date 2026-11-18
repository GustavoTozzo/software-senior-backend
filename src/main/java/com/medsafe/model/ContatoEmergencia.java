package com.medsafe.model;

import jakarta.persistence.*;
import lombok.Data;

/** Familiar ou cuidador que o usuario quer alcancar com um toque. */
@Data
@Entity
@Table(name = "contatos_emergencia")
public class ContatoEmergencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 150)
    private String nome;

    /** Opcional: "Filha", "Vizinho", "Cuidadora"... */
    @Column(length = 50)
    private String parentesco;

    @Column(nullable = false, length = 20)
    private String telefone;
}
