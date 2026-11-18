package br.ufsc.mural.controller;

import static br.ufsc.mural.support.Fixtures.basico;
import static br.ufsc.mural.support.Fixtures.recado;
import static br.ufsc.mural.support.Tokens.tokenComSubject;
import static br.ufsc.mural.support.Tokens.tokenDe;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.ufsc.mural.config.SecurityConfig;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.service.RecadoService;
import br.ufsc.mural.service.UsuarioService;

@WebMvcTest(RecadoController.class)
@Import(SecurityConfig.class)
@DisplayName("RecadoController (camada web + segurança)")
class RecadoControllerTest {

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private RecadoService recadoService;

	@MockitoBean
	private UsuarioService usuarioService;

	// Necessário para o resource server subir; o token é simulado por jwt() e não passa pelo decoder
	@MockitoBean
	private JwtDecoder jwtDecoder;

	private Usuario autenticado(String username) {
		Usuario usuario = basico(username);
		when(usuarioService.buscarPorId(usuario.getUsuarioId())).thenReturn(Optional.of(usuario));
		return usuario;
	}

	@Nested
	@DisplayName("GET /recados")
	class Listar {

		@Test
		@DisplayName("deve exigir autenticação (401 com desafio Bearer)")
		void deveExigirToken() throws Exception {
			mvc.perform(get("/recados"))
					.andExpect(status().isUnauthorized())
					.andExpect(header().string("WWW-Authenticate", containsString("Bearer")));
		}

		@Test
		@DisplayName("deve listar recados para usuário autenticado")
		void deveListar() throws Exception {
			Usuario maria = basico("maria");
			when(recadoService.listar(0, 20)).thenReturn(new PageImpl<>(List.of(recado(1L, maria, "Olá, mural!"))));

			mvc.perform(get("/recados").with(tokenDe(maria)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$[0].id").value(1))
					.andExpect(jsonPath("$[0].autor").value("maria"))
					.andExpect(jsonPath("$[0].conteudo").value("Olá, mural!"));
		}
	}

	@Nested
	@DisplayName("GET /recados/{id}")
	class Buscar {

		@Test
		@DisplayName("deve retornar 404 para recado inexistente")
		void deveRetornar404() throws Exception {
			when(recadoService.buscar(99L)).thenReturn(Optional.empty());

			mvc.perform(get("/recados/99").with(tokenDe(basico("maria"))))
					.andExpect(status().isNotFound());
		}
	}

	@Nested
	@DisplayName("POST /recados")
	class Criar {

		@Test
		@DisplayName("deve criar recado em nome do usuário do token, ignorando qualquer autor enviado no corpo")
		void deveCriarComAutorDoToken() throws Exception {
			Usuario maria = autenticado("maria");
			when(recadoService.criar(any(), eq(maria))).thenReturn(recado(7L, maria, "Olá"));

			mvc.perform(post("/recados").with(tokenDe(maria))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"conteudo\":\"Olá\",\"autor\":\"bob\"}"))
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.autor").value("maria"));
			verify(recadoService).criar(any(), eq(maria));
		}

		@Test
		@DisplayName("deve recusar conteúdo acima de 280 caracteres sem chamar o serviço")
		void deveRecusarConteudoLongo() throws Exception {
			Usuario maria = autenticado("maria");

			mvc.perform(post("/recados").with(tokenDe(maria))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"conteudo\":\"" + "a".repeat(281) + "\"}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.campos[0]").value("conteudo"))
					.andExpect(content().string(not(containsString("Exception"))));
			verify(recadoService, never()).criar(any(), any());
		}

		@Test
		@DisplayName("deve retornar 401 se o usuário do token não existir mais")
		void deveRecusarUsuarioRemovido() throws Exception {
			UUID idInexistente = UUID.randomUUID();
			when(usuarioService.buscarPorId(idInexistente)).thenReturn(Optional.empty());

			mvc.perform(post("/recados").with(tokenComSubject(idInexistente.toString()))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"conteudo\":\"Olá\"}"))
					.andExpect(status().isUnauthorized());
		}

		@Test
		@DisplayName("deve retornar 401 se o subject do token não for um UUID")
		void deveRecusarSubjectInvalido() throws Exception {
			mvc.perform(post("/recados").with(tokenComSubject("nao-e-uuid"))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"conteudo\":\"Olá\"}"))
					.andExpect(status().isUnauthorized());
		}
	}

	@Nested
	@DisplayName("DELETE /recados/{id}")
	class Excluir {

		@Test
		@DisplayName("deve retornar 204 quando o serviço autoriza a exclusão")
		void deveExcluir() throws Exception {
			Usuario maria = autenticado("maria");
			when(recadoService.excluir(1L, maria)).thenReturn(true);

			mvc.perform(delete("/recados/1").with(tokenDe(maria)))
					.andExpect(status().isNoContent());
		}

		@Test
		@DisplayName("deve retornar 404 (e não 403) quando o recado é de outro usuário, sem revelar sua existência")
		void deveOcultarRecadoAlheio() throws Exception {
			Usuario bob = autenticado("bob");
			when(recadoService.excluir(1L, bob)).thenReturn(false);

			mvc.perform(delete("/recados/1").with(tokenDe(bob)))
					.andExpect(status().isNotFound());
		}
	}
}
