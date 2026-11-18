package com.medsafe.controller;

import com.medsafe.dto.ContatoEmergenciaRequest;
import com.medsafe.dto.ContatoEmergenciaResponse;
import com.medsafe.service.ContatoEmergenciaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/contatos-emergencia")
@RequiredArgsConstructor
public class ContatoEmergenciaController {

    private final ContatoEmergenciaService contatoService;

    @PostMapping
    public ResponseEntity<ContatoEmergenciaResponse> criar(@Valid @RequestBody ContatoEmergenciaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contatoService.criar(request));
    }

    @GetMapping
    public List<ContatoEmergenciaResponse> listar() {
        return contatoService.listar();
    }

    @GetMapping("/{id}")
    public ContatoEmergenciaResponse buscarPorId(@PathVariable Long id) {
        return contatoService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public ContatoEmergenciaResponse atualizar(
            @PathVariable Long id, @Valid @RequestBody ContatoEmergenciaRequest request) {
        return contatoService.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        contatoService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
