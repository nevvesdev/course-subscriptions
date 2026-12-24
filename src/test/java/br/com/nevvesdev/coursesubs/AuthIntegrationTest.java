package br.com.nevvesdev.coursesubs;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

    private static final String SENHA = "senha-segura-123";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveCadastrarUsuarioSemExporASenha() throws Exception {
        cadastrar(novoEmail(), SENHA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void deveRecusarEmailRepetidoMesmoComOutraCaixa() throws Exception {
        String email = novoEmail();
        cadastrar(email, SENHA).andExpect(status().isCreated());

        cadastrar(email.toUpperCase(), SENHA).andExpect(status().isConflict());
    }

    @Test
    void deveRecusarDadosInvalidos() throws Exception {
        cadastrar("nao-e-um-email", "123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void deveAcessarRotaProtegidaComTokenDoLogin() throws Exception {
        String email = novoEmail();
        cadastrar(email, SENHA);

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + logar(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void deveRecusarSenhaErradaEEmailInexistente() throws Exception {
        String email = novoEmail();
        cadastrar(email, SENHA);

        login(email, "senha-errada-123").andExpect(status().isUnauthorized());
        login(novoEmail(), SENHA).andExpect(status().isUnauthorized());
    }

    @Test
    void deveBloquearAcessoSemTokenOuComTokenAdulterado() throws Exception {
        String email = novoEmail();
        cadastrar(email, SENHA);

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + logar(email) + "x"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions cadastrar(String email, String senha) throws Exception {
        String corpo = """
                {"name": "Pessoa Teste", "email": "%s", "password": "%s"}
                """.formatted(email, senha);
        return mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions login(String email, String senha) throws Exception {
        String corpo = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, senha);
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private String logar(String email) throws Exception {
        String resposta = login(email, SENHA)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.accessToken");
    }

    private static String novoEmail() {
        return "teste-" + UUID.randomUUID() + "@exemplo.com";
    }
}