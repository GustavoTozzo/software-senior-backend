package com.medsafe.model;

import jakarta.persistence.*;
import lombok.Data;

/**
 * Medicamento conhecido do catalogo (por exemplo, os da Farmacia Popular), identificado pelo codigo de barras da caixa.
 * O codigo fica so com digitos, completado com zeros a esquerda ate 14 posicoes (GTIN-14).
 */
@Data
@Entity
@Table(name = "catalogo_medicamentos", uniqueConstraints = {
        @UniqueConstraint(name = "uk_catalogo_medicamentos_codigo_barras", columnNames = {"codigo_barras"})
})
public class CatalogoMedicamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_barras", nullable = false, length = 14)
    private String codigoBarras;

    /** Nome e concentracao, como aparece na lista oficial (ex.: LOSARTANA POTASSICA 50 MG). */
    @Column(nullable = false, length = 200)
    private String nome;

    /** Marca ou laboratorio do produto vendido com esse codigo. */
    @Column(length = 120)
    private String marca;

    /** Apresentacao da caixa (ex.: 50 MG COM REV CT BL AL PLAS PVDC INC X 30). */
    @Column(length = 300)
    private String apresentacao;

    /** Quantos comprimidos (ou unidades) vem na caixa; vazio quando nao se sabe. */
    @Column(name = "quantidade_na_caixa")
    private Integer quantidadeNaCaixa;

    /** Para que serve, como na lista oficial (ex.: HIPERTENSAO, DIABETES). */
    @Column(length = 80)
    private String indicacao;

    @Column(name = "farmacia_popular", nullable = false)
    private boolean farmaciaPopular = true;
}
