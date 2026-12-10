package com.medsafe.service;

import com.medsafe.dto.CatalogoMedicamentoResponse;
import com.medsafe.exception.BusinessException;
import com.medsafe.exception.ResourceNotFoundException;
import com.medsafe.repository.CatalogoMedicamentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta ao catalogo de medicamentos pelo codigo de barras da caixa (EAN-8, UPC-A, EAN-13 ou GTIN-14). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogoMedicamentoService {

    private static final int TAMANHO_GTIN = 14;
    private static final int TAMANHO_MINIMO = 8;

    private final CatalogoMedicamentoRepository catalogoRepository;

    public CatalogoMedicamentoResponse buscarPorCodigoBarras(String codigoBarras) {
        String chave = normalizar(codigoBarras);
        return catalogoRepository.findByCodigoBarras(chave)
                .map(CatalogoMedicamentoResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Código de barras não encontrado no catálogo"));
    }

    /**
     * Deixa so os digitos e completa com zeros a esquerda ate 14 posicoes, para que o EAN-13 impresso na caixa e o
     * GTIN-14 do mesmo produto resultem na mesma chave. Codigos fora de 8 a 14 digitos sao recusados.
     */
    public static String normalizar(String codigoBarras) {
        String digitos = codigoBarras == null ? "" : codigoBarras.replaceAll("\\D", "");
        if (digitos.length() < TAMANHO_MINIMO || digitos.length() > TAMANHO_GTIN) {
            throw new BusinessException("Código de barras inválido: informe de 8 a 14 dígitos");
        }
        return "0".repeat(TAMANHO_GTIN - digitos.length()) + digitos;
    }
}
