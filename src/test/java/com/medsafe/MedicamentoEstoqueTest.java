package com.medsafe;

import com.medsafe.model.Medicamento;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras de estoque da entidade, incluindo registros antigos sem horarios validos (que a API ja nao aceita criar). */
class MedicamentoEstoqueTest {

    private static Medicamento medicamento(int quantidade, String horarios) {
        Medicamento medicamento = new Medicamento();
        medicamento.setQuantidadeAtual(quantidade);
        medicamento.setHorariosProgramados(horarios);
        return medicamento;
    }

    @Test
    void semHorariosValidosNaoHaPrevisaoEOAvisoOlhaAQuantidade() {
        Medicamento poucas = medicamento(5, "");
        assertNull(poucas.diasRestantes());
        assertTrue(poucas.estoqueBaixo());

        Medicamento muitas = medicamento(6, "abc");
        assertNull(muitas.diasRestantes());
        assertFalse(muitas.estoqueBaixo());
    }

    @Test
    void horariosRepetidosContamUmaVezSo() {
        Medicamento medicamento = medicamento(10, "08:00,08:00,20:00");
        assertEquals(2, medicamento.dosesPorDia());
        assertEquals(5, medicamento.diasRestantes());
    }

    @Test
    void estoquePorDiaArredondaParaBaixo() {
        assertEquals(1, medicamento(5, "08:00,14:00,20:00").diasRestantes());
        assertEquals(0, medicamento(2, "08:00,14:00,20:00").diasRestantes());
    }
}
