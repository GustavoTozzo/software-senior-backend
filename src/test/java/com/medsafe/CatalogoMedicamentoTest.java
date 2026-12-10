package com.medsafe;

import com.medsafe.model.CatalogoMedicamento;
import com.medsafe.repository.CatalogoMedicamentoRepository;
import com.medsafe.service.CatalogoMedicamentoService;
import com.medsafe.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Catalogo de medicamentos: consulta pelo codigo de barras da caixa, em qualquer das formas do codigo. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogoMedicamentoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CatalogoMedicamentoRepository catalogoRepository;

    private void guardar(String codigoNormalizado, String nome, String marca, Integer quantidade) {
        CatalogoMedicamento item = new CatalogoMedicamento();
        item.setCodigoBarras(codigoNormalizado);
        item.setNome(nome);
        item.setMarca(marca);
        item.setApresentacao("50 MG COM REV CT BL AL PLAS X 30");
        item.setQuantidadeNaCaixa(quantidade);
        item.setIndicacao("HIPERTENSÃO");
        catalogoRepository.save(item);
    }

    private String bearer() throws Exception {
        return SessaoDeTeste.registrar(mockMvc, objectMapper, "Maria").bearer();
    }

    @Test
    void encontraOMedicamentoPeloEan13ImpressoNaCaixa() throws Exception {
        guardar("07891000000011", "LOSARTANA POTASSICA 50 MG", "EMS", 30);

        mockMvc.perform(get("/api/catalogo-medicamentos/7891000000011").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome", is("LOSARTANA POTASSICA 50 MG")))
                .andExpect(jsonPath("$.marca", is("EMS")))
                .andExpect(jsonPath("$.quantidadeNaCaixa", is(30)))
                .andExpect(jsonPath("$.indicacao", is("HIPERTENSÃO")))
                .andExpect(jsonPath("$.farmaciaPopular", is(true)));
    }

    @Test
    void oMesmoProdutoEAchadoComOuSemZerosAEsquerda() throws Exception {
        guardar("07891000000028", "METFORMINA 850 MG", "Generico", 60);
        String token = bearer();

        mockMvc.perform(get("/api/catalogo-medicamentos/07891000000028").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome", is("METFORMINA 850 MG")));
        mockMvc.perform(get("/api/catalogo-medicamentos/7891000000028").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeNaCaixa", is(60)));
    }

    @Test
    void quantidadeNaCaixaPodeFicarVazia() throws Exception {
        guardar("07891000000035", "XAROPE EXEMPLO", null, null);

        mockMvc.perform(get("/api/catalogo-medicamentos/7891000000035").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeNaCaixa", is(nullValue())))
                .andExpect(jsonPath("$.marca", is(nullValue())));
    }

    @Test
    void codigoDesconhecidoResponde404() throws Exception {
        mockMvc.perform(get("/api/catalogo-medicamentos/7899999999999").header("Authorization", bearer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("Código de barras não encontrado no catálogo")));
    }

    @Test
    void codigoInvalidoEhRecusadoComMensagem() throws Exception {
        String token = bearer();

        mockMvc.perform(get("/api/catalogo-medicamentos/abc").header("Authorization", token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", is("Código de barras inválido: informe de 8 a 14 dígitos")));
        mockMvc.perform(get("/api/catalogo-medicamentos/123").header("Authorization", token))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void semLoginResponde401() throws Exception {
        mockMvc.perform(get("/api/catalogo-medicamentos/7891000000011"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void normalizaCodigosParaGtin14() {
        assertEquals("07891000000011", CatalogoMedicamentoService.normalizar("7891000000011"));
        assertEquals("07891000000011", CatalogoMedicamentoService.normalizar("789 1000 000011"));
        assertEquals("07891000000011", CatalogoMedicamentoService.normalizar("07891000000011"));
        assertEquals("00000012345670", CatalogoMedicamentoService.normalizar("12345670"));
        assertThrows(BusinessException.class, () -> CatalogoMedicamentoService.normalizar(null));
        assertThrows(BusinessException.class, () -> CatalogoMedicamentoService.normalizar("1234567"));
        assertThrows(BusinessException.class, () -> CatalogoMedicamentoService.normalizar("123456789012345"));
    }
}
