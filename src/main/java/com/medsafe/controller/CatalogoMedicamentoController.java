package com.medsafe.controller;

import com.medsafe.dto.CatalogoMedicamentoResponse;
import com.medsafe.service.CatalogoMedicamentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Catalogo de medicamentos (ex.: Farmacia Popular): o app consulta pelo codigo de barras lido na caixa. */
@RestController
@RequestMapping("/api/catalogo-medicamentos")
@RequiredArgsConstructor
public class CatalogoMedicamentoController {

    private final CatalogoMedicamentoService catalogoService;

    @GetMapping("/{codigoBarras}")
    public CatalogoMedicamentoResponse buscarPorCodigoBarras(@PathVariable String codigoBarras) {
        return catalogoService.buscarPorCodigoBarras(codigoBarras);
    }
}
