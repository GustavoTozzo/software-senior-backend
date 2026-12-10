package com.medsafe.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

@Data
@Entity
@Table(name = "medicamentos", uniqueConstraints = {
        @UniqueConstraint(name = "uk_medicamentos_usuario_codigo_barras", columnNames = {"usuario_id", "codigo_barras"})
})
public class Medicamento {

    /** Com quantos dias de estoque (ou menos) o aviso de reposicao aparece. */
    public static final int LIMITE_DIAS_ESTOQUE_BAIXO = 5;

    /** Sem horarios para estimar o ritmo de consumo, o aviso volta a olhar so a quantidade restante. */
    public static final int LIMITE_UNIDADES_SEM_HORARIO = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "nome_comercial", nullable = false, length = 150)
    private String nomeComercial;

    @Column(name = "codigo_barras", length = 50)
    private String codigoBarras;

    @Min(0)
    @Column(name = "quantidade_atual", nullable = false)
    private Integer quantidadeAtual;

    @Column(name = "dose_frequencia", nullable = false, length = 100)
    private String doseFrequencia;

    @Column(name = "horarios_programados", nullable = false, columnDefinition = "TEXT")
    private String horariosProgramados;

    /** Dia do cadastro: o calendario do historico conta os dias sem registro a partir dele. */
    @Column(name = "criado_em", nullable = false)
    private LocalDate criadoEm = LocalDate.now();

    /** Quantas doses por dia estao programadas (cada dose consome 1 unidade). */
    public int dosesPorDia() {
        return Horarios.interpretar(horariosProgramados).size();
    }

    /** Dias inteiros que o estoque cobre no ritmo atual; null quando nao ha horarios para estimar. */
    public Integer diasRestantes() {
        int doses = dosesPorDia();
        if (quantidadeAtual == null || doses == 0) {
            return null;
        }
        return quantidadeAtual / doses;
    }

    /** Retirado na Farmacia Popular: o app lembra quando o proximo fornecimento e liberado. */
    @Column(name = "farmacia_popular", nullable = false)
    private boolean farmaciaPopular;

    @Column(name = "ultima_retirada")
    private LocalDate ultimaRetirada;

    /** Prazo entre retiradas, em dias (o programa libera um novo fornecimento depois desse intervalo). */
    @Column(name = "intervalo_retirada_dias", nullable = false)
    private int intervaloRetiradaDias = 30;

    /** Data a partir da qual a proxima retirada e liberada; null se nao e Farmacia Popular ou nunca retirou. */
    public LocalDate proximaRetirada() {
        if (!farmaciaPopular || ultimaRetirada == null) {
            return null;
        }
        return ultimaRetirada.plusDays(intervaloRetiradaDias);
    }

    /** Previsao de reposicao: o estoque acaba em {@value #LIMITE_DIAS_ESTOQUE_BAIXO} dias ou menos. */
    public boolean estoqueBaixo() {
        if (quantidadeAtual == null) {
            return false;
        }
        Integer dias = diasRestantes();
        return dias != null ? dias <= LIMITE_DIAS_ESTOQUE_BAIXO : quantidadeAtual <= LIMITE_UNIDADES_SEM_HORARIO;
    }
}
