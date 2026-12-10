package com.medsafe.model;

/** Como foi o dia de um medicamento no calendario do historico. */
public enum SituacaoDoDia {
    /** Todas as doses que ja deviam ter sido tomadas foram tomadas. */
    COMPLETO,
    /** Parte das doses foi tomada (por exemplo, tomou de manha e nao tomou a noite). */
    PARCIAL,
    /** Nenhuma dose foi tomada. */
    NAO_TOMADO
}
